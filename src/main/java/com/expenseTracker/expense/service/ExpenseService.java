package com.expenseTracker.expense.service;

import com.expenseTracker.account.entity.Account;
import com.expenseTracker.account.repository.AccountRepository;
import com.expenseTracker.account.service.AccountService;
import com.expenseTracker.code.entity.Code;
import com.expenseTracker.code.repository.CodeRepository;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.expense.dto.ConfirmedApproval;
import com.expenseTracker.expense.dto.ExpenseCategorySummaryResponse;
import com.expenseTracker.expense.dto.ExpenseResponse;
import com.expenseTracker.expense.dto.ExpenseSummaryResponse;
import com.expenseTracker.expense.entity.Expense;
import com.expenseTracker.expense.dto.ImportedExpense;
import com.expenseTracker.expense.repository.ExpenseRepository;
import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ExpenseService {

    public static final String CATEGORY_GROUP_ID = "CATEGORY";

    // 지출상태 공통코드(EXPENSESTATUS). 승인은 지출 목록·합계에서 빠지고 승인내역 메뉴에만 보인다
    public static final String EXPENSE_STATUS_APPROVED = "EXPENSESTATUS_001";
    public static final String EXPENSE_STATUS_CONFIRMED = "EXPENSESTATUS_002";

    // 화면의 할부 드롭다운 옵션과 같아야 한다 (1=일시불). 카드 이용내역 업로드(ExpenseImportService)도 같은 범위만 허용한다
    static final Set<Integer> INSTALLMENT_OPTIONS = Set.of(1, 2, 3, 4, 5, 6, 10, 12, 24);

    private final ExpenseRepository expenseRepository;
    private final AccountRepository accountRepository;
    private final CodeRepository codeRepository;
    private final UserRepository userRepository;

    /**
     * 지정한 월에 청구분이 있는 지출을 키워드/결제수단/카테고리 조건으로 검색 (빈 값 조건은 무시).
     * 할부는 그 달 회차 1행으로 펼치며, 청구일 내림차순으로 정렬한다.
     */
    @Transactional(readOnly = true)
    public List<ExpenseResponse> searchExpenses(String loginId, YearMonth yearMonth, String keyword, Long accountId, String categoryCd) {
        User user = findActiveUser(loginId);
        return toResponses(findCharging(user.getUserId(), yearMonth, keyword, accountId, categoryCd), e -> yearMonth).stream()
                .sorted(Comparator.comparing(ExpenseResponse::chargeDt).reversed()
                        .thenComparing(Comparator.comparing(ExpenseResponse::expenseId).reversed()))
                .toList();
    }

    /**
     * 월 요약. 검색 조건과 무관하게 해당 월 전체 기준으로 집계한다.
     * 고정지출·수입 합계는 다른 도메인 값이라 Facade가 구해 넘겨준다.
     */
    @Transactional(readOnly = true)
    public ExpenseSummaryResponse findMonthSummary(String loginId, YearMonth yearMonth, BigDecimal fixedExpenseTotal,
                                                   BigDecimal incomeTotal) {
        User user = findActiveUser(loginId);
        List<Expense> monthExpenses = findCharging(user.getUserId(), yearMonth, "", null, "");
        YearMonth prevMonth = yearMonth.minusMonths(1);
        BigDecimal expenseTotal = sumCharges(monthExpenses, yearMonth);
        BigDecimal prevExpenseTotal = sumCharges(findCharging(user.getUserId(), prevMonth, "", null, ""), prevMonth);

        BigDecimal available = incomeTotal.subtract(fixedExpenseTotal);
        BigDecimal usageRate = available.signum() > 0
                ? expenseTotal.multiply(BigDecimal.valueOf(100)).divide(available, 0, RoundingMode.HALF_UP)
                : null;

        return new ExpenseSummaryResponse(
                expenseTotal,
                fixedExpenseTotal,
                expenseTotal.add(fixedExpenseTotal),
                prevExpenseTotal,
                incomeTotal,
                available,
                available.subtract(expenseTotal),
                usageRate,
                summarizeByCategory(monthExpenses, yearMonth));
    }

    /** 그 달 청구분 합계 */
    private static BigDecimal sumCharges(List<Expense> expenses, YearMonth yearMonth) {
        return expenses.stream()
                .map(e -> chargeAmountOf(e.getAmount(), e.getInstallmentMonths(), installmentNoIn(e, yearMonth)))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(0, RoundingMode.HALF_UP);
    }

    /** 카테고리별 그 달 청구분 합계·건수. 사용자당 한 달 수십 건 규모라 메모리에서 집계한다 */
    private List<ExpenseCategorySummaryResponse> summarizeByCategory(List<Expense> expenses, YearMonth yearMonth) {
        Map<String, String> categoryNames = findCategoryNames();
        Map<String, List<Expense>> byCategory = expenses.stream()
                .collect(Collectors.groupingBy(Expense::getCategoryCd));

        return byCategory.entrySet().stream()
                .map(e -> new ExpenseCategorySummaryResponse(
                        e.getKey(),
                        categoryNames.getOrDefault(e.getKey(), e.getKey()),
                        sumCharges(e.getValue(), yearMonth),
                        e.getValue().size()))
                .sorted(Comparator.comparing(ExpenseCategorySummaryResponse::amount).reversed()
                        .thenComparing(ExpenseCategorySummaryResponse::categoryCd))
                .toList();
    }

    /** 지출 등록 */
    @Transactional
    public ExpenseResponse addExpense(String loginId, Long accountId, String categoryCd, LocalDate expenseDt, BigDecimal amount,
                                      Integer installmentMonths, String merchantNm, String memo, String fileGroupId) {
        User user = findActiveUser(loginId);
        validatePayment(user.getUserId(), accountId, installmentMonths, null);

        Expense expense = Expense.builder()
                .userId(user.getUserId())
                .accountId(accountId)
                .categoryCd(categoryCd)
                .expenseDt(expenseDt)
                .amount(amount)
                .installmentMonths(installmentMonths)
                .lastChargeDt(chargeDtOf(expenseDt, installmentMonths))
                .merchantNm(merchantNm)
                .memo(memo)
                .fileGroupId(fileGroupId)
                .expenseStatusCd(EXPENSE_STATUS_CONFIRMED)
                .useAt("Y")
                .delAt("N")
                .rgsUserId(loginId)
                .build();
        expenseRepository.save(expense);

        return toResponses(List.of(expense), e -> YearMonth.from(expenseDt)).getFirst();
    }

    /**
     * 카드 이용내역 업로드 일괄 등록. 결제수단·할부·카테고리·중복 검증은 ExpenseImportService 가 끝낸 건만 받는다.
     * 미사용 카드에 걸린 과거 내역도 실제 그 카드로 결제한 것이라 validatePayment(새 선택은 사용 중만) 를 거치지 않는다.
     */
    @Transactional
    public int addImportedExpenses(String loginId, List<ImportedExpense> items) {
        User user = findActiveUser(loginId);
        List<Expense> expenses = items.stream()
                .<Expense>map(i -> Expense.builder()
                        .userId(user.getUserId())
                        .accountId(i.accountId())
                        .categoryCd(i.categoryCd())
                        .expenseDt(i.expenseDt())
                        .amount(i.amount())
                        .installmentMonths(i.installmentMonths())
                        .lastChargeDt(chargeDtOf(i.expenseDt(), i.installmentMonths()))
                        .merchantNm(i.merchantNm())
                        .bizTypeNm(i.bizTypeNm())
                        .memo(i.memo())
                        .approvalNo(i.approvalNo())
                        .expenseStatusCd(i.expenseStatusCd())
                        .useAt("Y")
                        .delAt("N")
                        .rgsUserId(loginId)
                        .build())
                .toList();
        expenseRepository.saveAll(expenses);
        return expenses.size();
    }

    /**
     * 카드 이용내역 업로드의 확정 전환 — 승인 상태 지출을 결제확정으로 바꾼다.
     * 확정 금액이 승인 금액과 다를 수 있어(해외결제 환율·주유 선승인) 금액·할부도 파일 값으로 맞추고, 카테고리·메모는 그대로 둔다.
     * 본인·삭제되지 않음·승인 상태인 건만 바꾸며, 바꾼 건수를 반환한다.
     */
    @Transactional
    public int updateApprovedToConfirmed(String loginId, List<ConfirmedApproval> confirms) {
        if (confirms.isEmpty()) return 0;
        User user = findActiveUser(loginId);
        Map<Long, Expense> expenses = expenseRepository.findAllById(confirms.stream().map(ConfirmedApproval::expenseId).toList()).stream()
                .filter(e -> e.getUserId().equals(user.getUserId()) && "N".equals(e.getDelAt())
                        && EXPENSE_STATUS_APPROVED.equals(e.getExpenseStatusCd()))
                .collect(Collectors.toMap(Expense::getExpenseId, Function.identity()));

        int updatedCount = 0;
        for (ConfirmedApproval c : confirms) {
            Expense expense = expenses.get(c.expenseId());
            if (expense == null) continue;
            expense.setExpenseStatusCd(EXPENSE_STATUS_CONFIRMED);
            expense.setAmount(c.amount());
            expense.setInstallmentMonths(c.installmentMonths());
            expense.setLastChargeDt(chargeDtOf(expense.getExpenseDt(), c.installmentMonths()));
            expense.setUpdUserId(loginId);
            updatedCount++;
        }
        return updatedCount;
    }

    /**
     * 승인내역 — 결제확정 전인 승인 상태 지출 전체, 거래일·ID 내림차순 (월 필터 없음: 보통 1~2일 뒤 확정되어 빠진다).
     * 할부는 1회차 기준으로 펼친다 (총액·개월 수 표시용).
     */
    @Transactional(readOnly = true)
    public List<ExpenseResponse> findApprovals(String loginId) {
        User user = findActiveUser(loginId);
        return toResponses(expenseRepository.findByUserIdAndDelAtAndExpenseStatusCdOrderByExpenseDtDescExpenseIdDesc(
                user.getUserId(), "N", EXPENSE_STATUS_APPROVED), e -> YearMonth.from(e.getExpenseDt()));
    }

    /**
     * 지출 수정. 본인 소유이면서 삭제되지 않은 건만 수정 가능.
     * 금액·지출일자·할부 개월 수를 바꾸면 지난 달의 청구분 합계도 소급해서 바뀐다 (월 마감 개념 없음).
     */
    @Transactional
    public ExpenseResponse updateExpense(String loginId, Long expenseId, Long accountId, String categoryCd, LocalDate expenseDt,
                                         BigDecimal amount, Integer installmentMonths, String merchantNm, String memo, String fileGroupId) {
        User user = findActiveUser(loginId);
        Expense expense = findOwnedExpense(user.getUserId(), expenseId);
        validatePayment(user.getUserId(), accountId, installmentMonths, expense.getAccountId());

        expense.setAccountId(accountId);
        expense.setCategoryCd(categoryCd);
        expense.setExpenseDt(expenseDt);
        expense.setAmount(amount);
        expense.setInstallmentMonths(installmentMonths);
        expense.setLastChargeDt(chargeDtOf(expenseDt, installmentMonths));
        expense.setMerchantNm(merchantNm);
        expense.setMemo(memo);
        expense.setFileGroupId(fileGroupId);
        expense.setUpdUserId(loginId);

        return toResponses(List.of(expense), e -> YearMonth.from(expenseDt)).getFirst();
    }

    /**
     * 지출 논리 삭제. 할부라도 원 지출 1건이므로 모든 회차가 함께 사라진다.
     * 딸린 첨부파일을 함께 정리할 수 있도록 파일그룹ID를 반환한다.
     */
    @Transactional
    public String deleteExpense(String loginId, Long expenseId) {
        User user = findActiveUser(loginId);
        Expense expense = findOwnedExpense(user.getUserId(), expenseId);

        expense.setDelAt("Y");
        expense.setUpdUserId(loginId);

        return expense.getFileGroupId();
    }

    /**
     * [from, to] 각 월의 직접 지출 청구분 합계 (대시보드 추이용, 결제확정만). 할부는 월 분할분으로 나눠 해당 월에 더한다.
     * 기간 전체를 한 번에 읽고, 분할 규칙은 월 요약(sumCharges)과 같은 헬퍼를 쓴다. 지출이 없는 달도 0 으로 채운다.
     */
    @Transactional(readOnly = true)
    public Map<YearMonth, BigDecimal> sumMonthlyCharges(String loginId, YearMonth from, YearMonth to) {
        User user = findActiveUser(loginId);
        Map<YearMonth, BigDecimal> totals = new TreeMap<>();
        for (YearMonth m = from; !m.isAfter(to); m = m.plusMonths(1)) totals.put(m, BigDecimal.ZERO);

        expenseRepository.searchCharging(user.getUserId(), "N", EXPENSE_STATUS_CONFIRMED, from.atDay(1), to.atEndOfMonth(), "", null, "")
                .forEach(e -> {
                    YearMonth first = YearMonth.from(e.getExpenseDt());
                    YearMonth lastCharge = YearMonth.from(e.getLastChargeDt());
                    YearMonth start = first.isBefore(from) ? from : first;
                    YearMonth end = lastCharge.isAfter(to) ? to : lastCharge;
                    for (YearMonth m = start; !m.isAfter(end); m = m.plusMonths(1)) {
                        totals.merge(m, chargeAmountOf(e.getAmount(), e.getInstallmentMonths(), installmentNoIn(e, m)), BigDecimal::add);
                    }
                });
        totals.replaceAll((m, v) -> v.setScale(0, RoundingMode.HALF_UP));
        return totals;
    }

    /** 해당 계좌를 사용 중인(삭제되지 않은) 지출이 있는지 확인 */
    @Transactional(readOnly = true)
    public boolean isAccountInUse(Long accountId) {
        return expenseRepository.countByAccountIdAndDelAt(accountId, "N") > 0;
    }

    /** 청구 기간이 지정한 월과 겹치는 결제확정 지출 조회 (승인 상태는 승인내역 메뉴에만 보인다) */
    private List<Expense> findCharging(String userId, YearMonth yearMonth, String keyword, Long accountId, String categoryCd) {
        return expenseRepository.searchCharging(userId, "N", EXPENSE_STATUS_CONFIRMED, yearMonth.atDay(1), yearMonth.atEndOfMonth(),
                keyword, accountId, categoryCd);
    }

    /** 삭제되지 않은 사용자를 로그인ID로 조회, 없으면 예외 발생 */
    private User findActiveUser(String loginId) {
        return userRepository.findByLoginIdAndDelAt(loginId, "N")
                .orElseThrow(() -> new BusinessException("사용자를 찾을 수 없습니다."));
    }

    /** 본인 소유이면서 삭제되지 않은 지출 조회, 없으면 예외 발생 */
    private Expense findOwnedExpense(String userId, Long expenseId) {
        return expenseRepository.findById(expenseId)
                .filter(e -> e.getUserId().equals(userId) && "N".equals(e.getDelAt()))
                .orElseThrow(() -> new BusinessException("지출을 찾을 수 없습니다."));
    }

    /**
     * 결제수단·할부 검증.
     * ACCOUNT_ID 에는 FK가 없어 타 사용자 계좌ID를 실어 보낼 수 있으므로, 여기가 유일한 방어선이다.
     * 할부(2개월 이상)는 카드 결제일 때만 허용한다.
     * 미사용 결제수단은 새로 고를 수 없고, 기존 내역이 원래 결제수단(keepAccountId)을 그대로 두는 수정만 허용한다. 등록은 null.
     * 유형 검사와 사용여부 검사는 따로 한다 — 미사용 카드에 걸린 기존 할부도 카드 검사는 그대로 통과해야 한다.
     */
    private void validatePayment(String userId, Long accountId, int installmentMonths, Long keepAccountId) {
        if (!INSTALLMENT_OPTIONS.contains(installmentMonths)) {
            throw new BusinessException("지원하지 않는 할부 개월 수입니다.");
        }
        Account account = accountId == null ? null
                : accountRepository.findByAccountIdAndUserIdAndDelAt(accountId, userId, "N")
                        .orElseThrow(() -> new BusinessException("결제수단을 찾을 수 없습니다."));
        if (account != null && !AccountService.USE_Y.equals(account.getUseAt()) && !accountId.equals(keepAccountId)) {
            throw new BusinessException("사용하지 않는 결제수단은 선택할 수 없습니다.");
        }
        if (installmentMonths > 1 && (account == null || !AccountService.ACCOUNT_TYPE_CARD.equals(account.getAccountTypeCd()))) {
            throw new BusinessException("할부는 카드 결제일 때만 선택할 수 있습니다.");
        }
    }

    /** yearMonth 달의 회차(1부터). 조회 쿼리가 청구 기간 겹침을 보장하므로 1..installmentMonths 범위다 */
    private static int installmentNoIn(Expense e, YearMonth yearMonth) {
        return (int) ChronoUnit.MONTHS.between(YearMonth.from(e.getExpenseDt()), yearMonth) + 1;
    }

    /**
     * n회차 청구일. 앞 회차에 이어 더하지 않고 항상 원 결제일 기준으로 계산한다.
     * 이어 더하면 1/31 → 2/28 → 3/28 로 밀리지만, 원 결제일 기준이면 2월은 말일, 3월은 다시 31일이다.
     */
    private static LocalDate chargeDtOf(LocalDate expenseDt, int installmentNo) {
        return expenseDt.plusMonths(installmentNo - 1);
    }

    /** n회차 청구 금액. 카드사 관행대로 매월 floor(총액/개월), 끝전은 1회차에 합산한다 */
    private static BigDecimal chargeAmountOf(BigDecimal amount, int installmentMonths, int installmentNo) {
        BigDecimal base = amount.divide(BigDecimal.valueOf(installmentMonths), 0, RoundingMode.DOWN);
        return installmentNo == 1 ? amount.subtract(base.multiply(BigDecimal.valueOf(installmentMonths - 1))) : base;
    }

    /** CATEGORY 공통코드 ID → 코드명 */
    private Map<String, String> findCategoryNames() {
        return codeRepository.findByIdGroupId(CATEGORY_GROUP_ID).stream()
                .collect(Collectors.toMap(c -> c.getId().getCodeId(), Code::getCodeNm));
    }

    /** Expense 엔티티 목록을 monthOf 가 정한 달의 회차 행으로 변환 (결제수단명·카테고리명 포함) */
    private List<ExpenseResponse> toResponses(List<Expense> expenses, Function<Expense, YearMonth> monthOf) {
        // 참조된 계좌를 한 번에 조회해 항목 수만큼 SELECT가 나가지 않게 한다
        List<Long> accountIds = expenses.stream()
                .map(Expense::getAccountId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, Account> accounts = accountRepository.findAllById(accountIds).stream()
                .collect(Collectors.toMap(Account::getAccountId, a -> a));
        Map<String, String> categoryNames = findCategoryNames();

        return expenses.stream()
                .map(e -> {
                    Account account = e.getAccountId() != null ? accounts.get(e.getAccountId()) : null;
                    int installmentNo = installmentNoIn(e, monthOf.apply(e));
                    return new ExpenseResponse(
                            e.getExpenseId(),
                            e.getCategoryCd(),
                            categoryNames.getOrDefault(e.getCategoryCd(), e.getCategoryCd()),
                            e.getAccountId(),
                            account != null ? account.getAccountNm() : null,
                            e.getExpenseDt(),
                            e.getAmount(),
                            e.getInstallmentMonths(),
                            installmentNo,
                            chargeDtOf(e.getExpenseDt(), installmentNo),
                            chargeAmountOf(e.getAmount(), e.getInstallmentMonths(), installmentNo),
                            e.getMerchantNm(),
                            e.getBizTypeNm(),
                            e.getMemo(),
                            e.getFileGroupId());
                })
                .toList();
    }
}
