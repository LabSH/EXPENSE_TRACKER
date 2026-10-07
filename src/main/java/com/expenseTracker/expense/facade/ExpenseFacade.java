package com.expenseTracker.expense.facade;

import com.expenseTracker.account.service.AccountService;
import com.expenseTracker.attachfile.service.AttachFileService;
import com.expenseTracker.code.dto.CodeResponse;
import com.expenseTracker.expense.dto.AddExpenseRequest;
import com.expenseTracker.expense.dto.ExpenseResponse;
import com.expenseTracker.expense.dto.ExpenseSummaryResponse;
import com.expenseTracker.expense.service.ExpenseService;
import com.expenseTracker.fixedexpense.service.FixedExpenseService;
import com.expenseTracker.income.service.IncomeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
                req.installmentMonths(), req.content(), req.memo(), req.fileGroupId());
    }

    /** 지출 수정 */
    public ExpenseResponse updateExpense(String loginId, Long expenseId, AddExpenseRequest req) {
        attachFileService.validateGroupOwner(req.fileGroupId(), loginId);
        return expenseService.updateExpense(loginId, expenseId, req.accountId(), req.categoryCd(), req.expenseDt(), req.amount(),
                req.installmentMonths(), req.content(), req.memo(), req.fileGroupId());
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
