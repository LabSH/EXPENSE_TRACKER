package com.expenseTracker.expense.facade;

import com.expenseTracker.account.service.AccountService;
import com.expenseTracker.attachfile.service.AttachFileService;
import com.expenseTracker.code.dto.CodeResponse;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.expense.dto.AddExpenseRequest;
import com.expenseTracker.expense.dto.ExpenseImportCardAccountResponse;
import com.expenseTracker.expense.dto.ExpenseImportPreviewResponse;
import com.expenseTracker.expense.dto.ExpenseImportResultResponse;
import com.expenseTracker.expense.dto.ImportCardMappingRequest;
import com.expenseTracker.expense.dto.ImportExpenseRequest;
import com.expenseTracker.expense.parser.CardStatementRow;
import com.expenseTracker.expense.parser.CardStatementParser;
import com.expenseTracker.expense.service.ExpenseImportService;
import com.expenseTracker.expense.dto.ExpenseResponse;
import com.expenseTracker.expense.dto.ExpenseSummaryResponse;
import com.expenseTracker.expense.service.ExpenseService;
import com.expenseTracker.fixedexpense.service.FixedExpenseService;
import com.expenseTracker.income.service.IncomeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.YearMonth;
import java.util.List;

/** 지출 화면에서 필요한 지출·계좌·고정지출·수입·첨부파일 서비스 호출을 조합한다. */
@Service
@RequiredArgsConstructor
public class ExpenseFacade {

    private final ExpenseService expenseService;
    private final AccountService accountService;
    private final FixedExpenseService fixedExpenseService;
    private final IncomeService incomeService;
    private final AttachFileService attachFileService;
    private final ExpenseImportService expenseImportService;
    // 카드사별 이용내역 파서 — 등록된 구현체가 곧 업로드 가능한 카드사 목록이다
    private final List<CardStatementParser> cardStatementParsers;

    /** 지정한 월에 청구분이 있는 지출을 키워드/결제수단/카테고리 조건으로 검색 */
    public List<ExpenseResponse> searchExpenses(String loginId, YearMonth yearMonth, String keyword, Long accountId, String categoryCd) {
        return expenseService.searchExpenses(loginId, yearMonth, keyword, accountId, categoryCd);
    }

    /** 월 요약 — 그 달 고정지출 합계와 수입 합계를 함께 실어 계산한다 */
    public ExpenseSummaryResponse findMonthSummary(String loginId, YearMonth yearMonth) {
        return expenseService.findMonthSummary(loginId, yearMonth,
                fixedExpenseService.calculateMonthlyTotal(loginId, yearMonth),
                incomeService.sumMonthTotal(loginId, yearMonth));
    }

    /** 결제수단 입력 드롭다운 옵션 — 카드·계좌·현금 중 사용 중인 것만 */
    public List<CodeResponse> findAccountOptions(String loginId) {
        return accountService.findMyAccountOptions(loginId);
    }

    /** 결제수단 필터 드롭다운 옵션 — 과거 내역 검색용이라 미사용까지 포함 */
    public List<CodeResponse> findAccountFilterOptions(String loginId) {
        return accountService.findMyAccountFilterOptions(loginId);
    }

    /** 카드 유형 계좌ID 목록 — 화면에서 할부 드롭다운을 열지 판단하는 데 쓴다. 미사용 카드의 기존 할부 수정도 있어 전체 카드 기준 */
    public List<String> findCardAccountIds(String loginId) {
        return accountService.findMyAccountFilterOptions(loginId, AccountService.ACCOUNT_TYPE_CARD).stream()
                .map(CodeResponse::codeId)
                .toList();
    }

    /** 지출 등록 */
    public ExpenseResponse addExpense(String loginId, AddExpenseRequest req) {
        attachFileService.validateGroupOwner(req.fileGroupId(), loginId);
        return expenseService.addExpense(loginId, req.accountId(), req.categoryCd(), req.expenseDt(), req.amount(),
                req.installmentMonths(), req.merchantNm(), req.memo(), req.fileGroupId());
    }

    /** 지출 수정 */
    public ExpenseResponse updateExpense(String loginId, Long expenseId, AddExpenseRequest req) {
        attachFileService.validateGroupOwner(req.fileGroupId(), loginId);
        return expenseService.updateExpense(loginId, expenseId, req.accountId(), req.categoryCd(), req.expenseDt(), req.amount(),
                req.installmentMonths(), req.merchantNm(), req.memo(), req.fileGroupId());
    }

    /** 승인내역 — 결제확정 전인 승인 상태 지출 (지출 목록·합계에는 나오지 않는다) */
    public List<ExpenseResponse> findApprovals(String loginId) {
        return expenseService.findApprovals(loginId);
    }

    /** 이용내역 업로드를 지원하는 카드사(발급기관 코드) 목록 — 업로드 버튼의 카드사 선택 모달에 쓴다 */
    public List<String> findImportIssuerCds() {
        return cardStatementParsers.stream().map(CardStatementParser::issuerCd).sorted().toList();
    }

    /**
     * 카드 이용내역 업로드 미리보기 — 선택한 카드사 형식으로 파일을 읽어 행 상태를 판정하고,
     * 처음 보는 카드를 연결할 카드 목록을 함께 준다 (DB 쓰기 없음).
     */
    public ExpenseImportPreviewResponse previewImport(String loginId, String issuerCd, MultipartFile file) {
        List<CardStatementRow> rows = findParser(issuerCd).parse(file);
        ExpenseImportService.Preview preview = expenseImportService.previewRows(loginId, issuerCd, rows);
        return new ExpenseImportPreviewResponse(preview.rows(), preview.cards(), findImportCardAccounts(loginId));
    }

    /**
     * 카드 이용내역 최종 등록. 파일을 다시 읽어 거래 값은 서버 파싱 결과만 쓰고, 요청에서는 행 선택·카테고리·카드 연결만 받는다.
     * 카드 연결 저장과 지출 등록을 한 트랜잭션으로 묶어, 중간에 오류가 나면 아무것도 남기지 않는다.
     */
    @Transactional
    public ExpenseImportResultResponse addImportedExpenses(String loginId, String issuerCd, MultipartFile file, ImportExpenseRequest req) {
        List<CardStatementRow> rows = findParser(issuerCd).parse(file);
        List<ImportCardMappingRequest> mappings = req.cardMappings() != null ? req.cardMappings() : List.of();

        expenseImportService.validateCardMappings(loginId, issuerCd, rows, mappings);
        mappings.forEach(m -> accountService.assignCardMatchNo(loginId, m.accountId(), issuerCd, m.cardMatchNo(), m.replaceExisting()));

        ExpenseImportService.ResolvedImport resolved = expenseImportService.resolveImportRows(loginId, issuerCd, rows, req.rows());
        int addedCount = expenseService.addImportedExpenses(loginId, resolved.items());
        int confirmedCount = expenseService.updateApprovedToConfirmed(loginId, resolved.confirms());
        return new ExpenseImportResultResponse(addedCount, resolved.approvalCount(), confirmedCount, resolved.skippedDuplicateCount(), mappings.size());
    }

    /** 카드사(발급기관 코드)에 맞는 이용내역 파서, 지원하지 않는 카드사면 예외 */
    private CardStatementParser findParser(String issuerCd) {
        return cardStatementParsers.stream()
                .filter(p -> p.issuerCd().equals(issuerCd))
                .findFirst()
                .orElseThrow(() -> new BusinessException("이용내역 업로드를 지원하지 않는 카드사입니다."));
    }

    /** 카드 연결 드롭다운 옵션 — 새로 고르는 것이라 사용 중인 카드 유형 계좌만 */
    private List<ExpenseImportCardAccountResponse> findImportCardAccounts(String loginId) {
        return accountService.findMyAccounts(loginId).stream()
                .filter(a -> AccountService.ACCOUNT_TYPE_CARD.equals(a.accountTypeCd()) && AccountService.USE_Y.equals(a.useAt()))
                .map(a -> new ExpenseImportCardAccountResponse(a.accountId(), a.accountNm(), a.issuerCd(), a.issuerNm(), a.cardMatchNo(),
                        a.defaultCategoryCd()))
                .toList();
    }

    /**
     * 지출을 논리 삭제하고 딸린 첨부파일도 함께 논리 삭제한다.
     * 지출만 지워지고 첨부파일이 남는 일이 없도록 한 트랜잭션으로 묶는다.
     */
    @Transactional
    public void deleteExpense(String loginId, Long expenseId) {
        String fileGroupId = expenseService.deleteExpense(loginId, expenseId);
        if (fileGroupId != null && !fileGroupId.isBlank()) {
            attachFileService.deleteByGroup(fileGroupId, loginId);
        }
    }
}
