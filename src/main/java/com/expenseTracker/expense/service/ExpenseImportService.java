package com.expenseTracker.expense.service;

import com.expenseTracker.account.entity.Account;
import com.expenseTracker.account.service.AccountService;
import com.expenseTracker.code.repository.CodeRepository;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.expense.dto.ConfirmedApproval;
import com.expenseTracker.expense.dto.ExpenseImportCardResponse;
import com.expenseTracker.expense.dto.ExpenseImportRowResponse;
import com.expenseTracker.expense.dto.ImportCardMappingRequest;
import com.expenseTracker.expense.dto.ImportExpenseRowRequest;
import com.expenseTracker.expense.parser.CardStatementRow;
import com.expenseTracker.expense.dto.ExpenseImportRowStatus;
import com.expenseTracker.expense.dto.ImportedExpense;
import com.expenseTracker.expense.entity.Expense;
import com.expenseTracker.expense.repository.ExpenseRepository;
import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 카드 이용내역 업로드의 업무 규칙 — 행 상태 판정, 중복 확인, 카드 연결·카테고리 검증.
 * 미리보기(previewRows)와 최종 등록(resolveImportRows)이 같은 판정(classify)을 써서 두 결과가 어긋나지 않게 한다.
 */
@Service
@RequiredArgsConstructor
public class ExpenseImportService {

    private static final String PURCHASE_APPROVED = "승인";
    private static final String PURCHASE_CONFIRMED = "결제확정";
    private static final String PURCHASE_APPROVAL_CANCELED = "승인취소";

    private final AccountService accountService;
    private final ExpenseRepository expenseRepository;
    private final CodeRepository codeRepository;
    private final UserRepository userRepository;

    /** 미리보기 결과: 행 목록 + 이용카드별 매칭 요약 */
    public record Preview(List<ExpenseImportRowResponse> rows, List<ExpenseImportCardResponse> cards) {}

    /** 최종 등록할 건, 결제확정으로 전환할 승인 건, 그 사이 이미 등록돼 건너뛴 건수 */
    public record ResolvedImport(List<ImportedExpense> items, List<ConfirmedApproval> confirms, int skippedDuplicateCount) {
        /** 새로 등록할 건 중 승인 상태(승인내역으로 가는) 건수 */
        public int approvalCount() {
            return (int) items.stream().filter(i -> ExpenseService.EXPENSE_STATUS_APPROVED.equals(i.expenseStatusCd())).count();
        }
    }

    /** 판정 결과 1행. existingExpenseId 는 CONFIRM 일 때만 값이 있다 (전환할 승인 건) */
    private record Classified(CardStatementRow row, Account account, ExpenseImportRowStatus status, String message,
                              Long existingExpenseId) {
        Classified(CardStatementRow row, Account account, ExpenseImportRowStatus status, String message) {
            this(row, account, status, message, null);
        }
    }

    /** 중복 판정 키 — 같은 계좌·거래일·승인번호 */
    private record DuplicateKey(Long accountId, LocalDate expenseDt, String approvalNo) {}

    /** 미리보기 — 행마다 상태를 판정하고 이용카드별 매칭 결과를 모은다 (DB 쓰기 없음) */
    @Transactional(readOnly = true)
    public Preview previewRows(String loginId, String issuerCd, List<CardStatementRow> rows) {
        User user = findActiveUser(loginId);
        Map<String, Account> cardsByMatchNo = accountService.findCardsByMatchNo(loginId, issuerCd);
        List<Classified> classified = classify(rows, cardsByMatchNo, findExisting(user.getUserId(), rows));

        List<ExpenseImportRowResponse> rowResponses = classified.stream().map(ExpenseImportService::toRowResponse).toList();

        Map<String, Long> rowCounts = rows.stream()
                .filter(r -> r.cardMatchNo() != null)
                .collect(Collectors.groupingBy(CardStatementRow::cardMatchNo, LinkedHashMap::new, Collectors.counting()));
        List<ExpenseImportCardResponse> cards = rowCounts.entrySet().stream()
                .map(e -> {
                    Account account = cardsByMatchNo.get(e.getKey());
                    return new ExpenseImportCardResponse(e.getKey(), e.getValue().intValue(),
                            account != null ? account.getAccountId() : null,
                            account != null ? account.getAccountNm() : null,
                            account != null && isUnused(account),
                            account != null ? account.getDefaultCategoryCd() : null);
                })
                .toList();
        return new Preview(rowResponses, cards);
    }

    /**
     * 최종 등록 전 카드 연결 요청 검증 — 파일에 있는 번호인지, 아직 연결되지 않은 번호인지, 요청 안에서 겹치지 않는지.
     * 계좌 소유·카드 유형·사용여부·번호 중복은 AccountService.assignCardMatchNo 가 확인한다.
     */
    // 카드 연결 저장·지출 등록과 같은 트랜잭션(ExpenseFacade.addImportedExpenses)에 참여한다
    @Transactional
    public void validateCardMappings(String loginId, String issuerCd, List<CardStatementRow> rows, List<ImportCardMappingRequest> mappings) {
        if (mappings.isEmpty()) return;
        Set<String> matchNosInFile = rows.stream().map(CardStatementRow::cardMatchNo).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<String, Account> cardsByMatchNo = accountService.findCardsByMatchNo(loginId, issuerCd);
        Set<String> seenMatchNos = new HashSet<>();
        Set<Long> seenAccountIds = new HashSet<>();

        for (ImportCardMappingRequest m : mappings) {
            if (!matchNosInFile.contains(m.cardMatchNo())) {
                throw new BusinessException("파일에 없는 카드번호(" + m.cardMatchNo() + ")입니다. 다시 업로드해 주세요.");
            }
            if (cardsByMatchNo.containsKey(m.cardMatchNo())) {
                throw new BusinessException("카드번호 " + m.cardMatchNo() + "은(는) 이미 '" + cardsByMatchNo.get(m.cardMatchNo()).getAccountNm()
                        + "'에 연결되어 있습니다. 다시 업로드해 주세요.");
            }
            if (!seenMatchNos.add(m.cardMatchNo())) {
                throw new BusinessException("카드번호 " + m.cardMatchNo() + "을(를) 두 번 연결할 수 없습니다.");
            }
            if (!seenAccountIds.add(m.accountId())) {
                throw new BusinessException("한 카드에 카드번호를 두 개 연결할 수 없습니다.");
            }
        }
    }

    /**
     * 최종 등록할 행 확정. 거래 값은 서버가 다시 파싱한 것만 쓰고, 요청에서는 행 선택과 카테고리만 받는다.
     * 카드 연결을 저장한 뒤에 호출해야 새로 연결한 카드가 반영된다 (같은 트랜잭션, 조회 전 자동 flush).
     * 그 사이 이미 등록된 건(DUPLICATE)은 오류 없이 건너뛰고, 그 밖에 등록할 수 없는 행이 있으면 전체를 거부한다.
     * 카드를 새로 연결한 행(화면에서는 NEED_MAPPING)도 여기서 다시 판정하므로 READY 또는 CONFIRM 으로 처리된다.
     */
    // 카드 연결 저장·지출 등록과 같은 트랜잭션(ExpenseFacade.addImportedExpenses)에 참여한다
    @Transactional
    public ResolvedImport resolveImportRows(String loginId, String issuerCd, List<CardStatementRow> rows, List<ImportExpenseRowRequest> reqRows) {
        User user = findActiveUser(loginId);
        Map<Integer, Classified> byRowNo = classify(rows, accountService.findCardsByMatchNo(loginId, issuerCd),
                findExisting(user.getUserId(), rows)).stream()
                .collect(Collectors.toMap(c -> c.row().rowNo(), Function.identity()));
        Set<String> categoryCds = findUsableCategoryCds();
        Set<Integer> seenRowNos = new HashSet<>();

        List<ImportedExpense> items = new ArrayList<>();
        List<ConfirmedApproval> confirms = new ArrayList<>();
        int skippedDuplicateCount = 0;
        for (ImportExpenseRowRequest req : reqRows) {
            Classified c = byRowNo.get(req.rowNo());
            if (c == null || !req.approvalNo().equals(c.row().approvalNo()) || !seenRowNos.add(req.rowNo())) {
                throw new BusinessException("파일 내용이 미리보기와 다릅니다. 다시 업로드해 주세요.");
            }
            if (c.status() == ExpenseImportRowStatus.DUPLICATE) {
                skippedDuplicateCount++;
                continue;
            }
            CardStatementRow row = c.row();
            if (c.status() == ExpenseImportRowStatus.CONFIRM) {
                // 기존 카테고리를 유지하므로 요청의 카테고리는 보지 않는다
                confirms.add(new ConfirmedApproval(c.existingExpenseId(), row.amount(), row.installmentMonths()));
                continue;
            }
            if (c.status() != ExpenseImportRowStatus.READY) {
                throw new BusinessException(req.rowNo() + "행은 등록할 수 없습니다. (" + c.message() + ")");
            }
            if (!categoryCds.contains(req.categoryCd())) {
                throw new BusinessException(req.rowNo() + "행의 카테고리가 올바르지 않습니다.");
            }
            items.add(new ImportedExpense(c.account().getAccountId(), req.categoryCd(), row.expenseDt(), row.amount(),
                    row.installmentMonths(), row.merchantNm(), row.bizTypeNm(), row.memo(), row.approvalNo(),
                    isApproval(row) ? ExpenseService.EXPENSE_STATUS_APPROVED : ExpenseService.EXPENSE_STATUS_CONFIRMED));
        }
        return new ResolvedImport(items, confirms, skippedDuplicateCount);
    }

    /**
     * 행 상태 판정. ExpenseImportRowStatus 의 선언 순서가 우선순위다.
     * 파일 안의 중복은 이용카드 3자리 기준으로 본다(아직 연결되지 않은 카드도 판정하기 위해).
     */
    private List<Classified> classify(List<CardStatementRow> rows, Map<String, Account> cardsByMatchNo, Map<DuplicateKey, Expense> existing) {
        Set<String> seenInFile = new HashSet<>();
        List<Classified> result = new ArrayList<>();
        for (CardStatementRow row : rows) {
            Account account = row.cardMatchNo() != null ? cardsByMatchNo.get(row.cardMatchNo()) : null;
            result.add(classifyRow(row, account, existing, seenInFile));
        }
        return result;
    }

    /** 한 행의 상태 판정. 위에서부터 처음 걸리는 상태로 정한다 */
    private Classified classifyRow(CardStatementRow row, Account account, Map<DuplicateKey, Expense> existing, Set<String> seenInFile) {
        if (row.parseError() != null) {
            return new Classified(row, account, ExpenseImportRowStatus.INVALID, row.parseError());
        }
        if (!row.cancelStatus().isEmpty()) {
            return new Classified(row, account, ExpenseImportRowStatus.CANCELED, "취소된 거래입니다. (" + row.cancelStatus() + ")");
        }
        if (PURCHASE_APPROVAL_CANCELED.equals(row.purchaseType())) {
            return new Classified(row, account, ExpenseImportRowStatus.CANCELED, "취소된 거래입니다. (승인취소)");
        }
        if (!PURCHASE_APPROVED.equals(row.purchaseType()) && !PURCHASE_CONFIRMED.equals(row.purchaseType())) {
            return new Classified(row, account, ExpenseImportRowStatus.UNSUPPORTED,
                    "등록하지 않는 매입구분입니다. (" + row.purchaseType() + ")");
        }
        String unsupported = unsupportedReason(row);
        if (unsupported != null) {
            return new Classified(row, account, ExpenseImportRowStatus.UNSUPPORTED, unsupported);
        }
        if (!seenInFile.add(row.cardMatchNo() + "|" + row.expenseDt() + "|" + row.approvalNo())) {
            return new Classified(row, account, ExpenseImportRowStatus.DUPLICATE, "파일 안에 같은 거래가 이미 있습니다.");
        }
        if (account == null) {
            return new Classified(row, null, ExpenseImportRowStatus.NEED_MAPPING, "연결할 카드를 선택해 주세요.");
        }
        Expense found = existing.get(new DuplicateKey(account.getAccountId(), row.expenseDt(), row.approvalNo()));
        if (found != null) {
            // 승인내역에 있던 건이 결제확정으로 나온 경우만 전환하고, 나머지(같은 상태로 다시 올림·확정 뒤 승인 행)는 중복
            if (!isApproval(row) && ExpenseService.EXPENSE_STATUS_APPROVED.equals(found.getExpenseStatusCd())) {
                return new Classified(row, account, ExpenseImportRowStatus.CONFIRM, confirmMessage(found, row), found.getExpenseId());
            }
            return new Classified(row, account, ExpenseImportRowStatus.DUPLICATE, "이미 등록된 거래입니다.");
        }
        return new Classified(row, account, ExpenseImportRowStatus.READY, isUnused(account) ? "미사용 카드의 내역입니다." : null);
    }

    /** 매입구분이 승인인지 (등록하면 승인내역으로 간다) */
    private static boolean isApproval(CardStatementRow row) {
        return PURCHASE_APPROVED.equals(row.purchaseType());
    }

    /** 확정 전환 안내 — 확정 금액·할부가 승인 때와 다르면 바뀌는 값을 함께 알린다 */
    private static String confirmMessage(Expense approved, CardStatementRow row) {
        String message = "승인내역의 건을 결제확정으로 전환합니다. (카테고리 유지)";
        if (approved.getAmount().compareTo(row.amount()) != 0) {
            message += String.format(" 금액 %,d원 → %,d원", approved.getAmount().longValue(), row.amount().longValue());
        }
        if (!approved.getInstallmentMonths().equals(row.installmentMonths())) {
            message += " 할부 " + approved.getInstallmentMonths() + "개월 → " + row.installmentMonths() + "개월";
        }
        return message;
    }

    /** 등록할 수 없는 이용구분·할부·금액이면 그 사유, 아니면 null */
    private static String unsupportedReason(CardStatementRow row) {
        if (row.installmentMonths() == null) {
            return row.usageType().contains("할부")
                    ? "할부 개월 수를 읽지 못했습니다. 직접 등록해 주세요. (" + row.usageType() + ")"
                    : "지원하지 않는 이용구분입니다. (" + row.usageType() + ")";
        }
        if (!ExpenseService.INSTALLMENT_OPTIONS.contains(row.installmentMonths())) {
            return "지원하지 않는 할부 개월 수입니다. 직접 등록해 주세요. (" + row.usageType() + ")";
        }
        if (row.amount().compareTo(BigDecimal.ZERO) <= 0) {
            return "0원 이하 금액은 등록하지 않습니다.";
        }
        return null;
    }

    /**
     * 파일의 승인번호로 이미 등록된 지출을 중복 키별로 한 번에 조회 (삭제한 건은 다시 올릴 수 있다).
     * 승인·결제확정 상태를 모두 본다 — 확정 전환(CONFIRM)과 중복(DUPLICATE)을 가르는 데 상태가 필요하다.
     * 같은 키는 부분 UNIQUE 인덱스(ux_tb_ex_expense_approval)로 1건만 있다.
     */
    private Map<DuplicateKey, Expense> findExisting(String userId, List<CardStatementRow> rows) {
        Set<String> approvalNos = rows.stream().map(CardStatementRow::approvalNo).filter(Objects::nonNull).collect(Collectors.toSet());
        if (approvalNos.isEmpty()) return Map.of();
        Map<DuplicateKey, Expense> existing = new HashMap<>();
        expenseRepository.findByUserIdAndDelAtAndApprovalNoIn(userId, "N", approvalNos)
                .forEach(e -> existing.put(new DuplicateKey(e.getAccountId(), e.getExpenseDt(), e.getApprovalNo()), e));
        return existing;
    }

    /** 사용 중인 CATEGORY 공통코드 ID */
    private Set<String> findUsableCategoryCds() {
        return codeRepository.findByIdGroupId(ExpenseService.CATEGORY_GROUP_ID).stream()
                .filter(c -> AccountService.USE_Y.equals(c.getUseAt()))
                .map(c -> c.getId().getCodeId())
                .collect(Collectors.toSet());
    }

    /** 미사용(USE_AT=N) 카드인지 */
    private static boolean isUnused(Account account) {
        return !AccountService.USE_Y.equals(account.getUseAt());
    }

    /** 판정 결과를 미리보기 행 응답으로 변환 */
    private static ExpenseImportRowResponse toRowResponse(Classified c) {
        CardStatementRow row = c.row();
        Account account = c.account();
        return new ExpenseImportRowResponse(row.rowNo(), row.approvalNo(), row.expenseDt(), row.cardMatchNo(),
                account != null ? account.getAccountId() : null,
                account != null ? account.getAccountNm() : null,
                account != null && isUnused(account),
                row.merchantNm(), row.bizTypeNm(), row.memo(), row.amount(), row.installmentMonths(), row.usageType(),
                isApproval(row), c.status(), c.message());
    }

    /** 삭제되지 않은 사용자를 로그인ID로 조회, 없으면 예외 발생 */
    private User findActiveUser(String loginId) {
        return userRepository.findByLoginIdAndDelAt(loginId, "N")
                .orElseThrow(() -> new BusinessException("사용자를 찾을 수 없습니다."));
    }
}
