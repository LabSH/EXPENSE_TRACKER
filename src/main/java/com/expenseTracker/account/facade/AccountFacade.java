package com.expenseTracker.account.facade;

import com.expenseTracker.account.dto.AccountOverviewResponse;
import com.expenseTracker.account.dto.AccountResponse;
import com.expenseTracker.account.dto.AddAccountRequest;
import com.expenseTracker.account.service.AccountService;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.expense.service.ExpenseService;
import com.expenseTracker.fixedexpense.service.FixedExpenseService;
import com.expenseTracker.income.service.IncomeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 계좌·카드 화면에서 필요한 계좌 서비스 호출과 도메인 간 조합을 담당한다. */
@Service
@RequiredArgsConstructor
public class AccountFacade {

    // 지난 내역 때문에 삭제가 막힐 때 덧붙이는 안내
    private static final String USE_HINT = " 더 이상 쓰지 않는다면 미사용으로 바꿔 주세요.";

    private final AccountService accountService;
    private final FixedExpenseService fixedExpenseService;
    private final IncomeService incomeService;
    private final ExpenseService expenseService;

    /** 로그인한 사용자의 계좌·카드 목록과 결제수단별 고정지출 요약 조회 */
    public AccountOverviewResponse findMyAccountOverview(String loginId) {
        return new AccountOverviewResponse(
                accountService.findMyAccounts(loginId),
                fixedExpenseService.findAccountSummary(loginId));
    }

    /** 계좌·카드 등록 */
    public AccountResponse addAccount(String loginId, AddAccountRequest req) {
        return accountService.addAccount(loginId, req.accountTypeCd(), req.accountNm(), req.issuerCd(), req.cardMatchNo(),
                req.defaultCategoryCd(), req.memo());
    }

    /** 계좌·카드 수정 */
    public AccountResponse updateAccount(String loginId, Long accountId, AddAccountRequest req) {
        return accountService.updateAccount(loginId, accountId, req.accountTypeCd(), req.accountNm(), req.issuerCd(), req.cardMatchNo(),
                req.defaultCategoryCd(), req.memo());
    }

    /**
     * 계좌·카드 삭제. 이 계좌를 사용 중인 고정지출·수입·지출 내역이 있으면 삭제를 막는다.
     * ACCOUNT_ID 를 조용히 비우면 "어느 계좌로 들어오고 나간 돈인지"라는 사용자 입력이 사라지므로,
     * 진행 중인 고정지출이 있으면 결제수단을 먼저 바꾸게 하고, 지난 내역만 있으면 미사용 전환을 안내한다.
     * 본인 계좌인지 먼저 확인해, 남의 계좌 ID 로 사용 여부를 알아낼 수 없게 한다.
     */
    @Transactional
    public void deleteAccount(String loginId, Long accountId) {
        accountService.validateOwnedAccount(loginId, accountId);
        validateNoActiveFixedExpense(accountId, "삭제할 수 없습니다");
        if (fixedExpenseService.isAccountInUse(accountId)) {
            throw new BusinessException("이 계좌를 사용한 고정지출 내역이 있어 삭제할 수 없습니다." + USE_HINT);
        }
        if (incomeService.isAccountInUse(accountId)) {
            throw new BusinessException("이 계좌를 사용한 수입 내역이 있어 삭제할 수 없습니다." + USE_HINT);
        }
        if (expenseService.isAccountInUse(accountId)) {
            throw new BusinessException("이 계좌를 사용한 지출 내역이 있어 삭제할 수 없습니다." + USE_HINT);
        }
        accountService.deleteAccount(loginId, accountId);
    }

    /**
     * 계좌·카드 사용여부 전환. 미사용으로 바꿀 때 진행 중인 고정지출이 걸려 있으면 막는다
     * (만료 카드로 계속 청구되는 고정지출이 남지 않도록 결제수단을 먼저 바꾸게 한다).
     */
    @Transactional
    public AccountResponse changeAccountUse(String loginId, Long accountId, String useAt) {
        accountService.validateOwnedAccount(loginId, accountId);
        // useAt 은 요청 DTO 가 Y|N 으로 제한한다 — Y 가 아니면 미사용 전환
        if (!AccountService.USE_Y.equals(useAt)) {
            validateNoActiveFixedExpense(accountId, "미사용으로 바꿀 수 없습니다");
        }
        return accountService.changeUseAt(loginId, accountId, useAt);
    }

    /** 진행 중인(종료되지 않은) 고정지출이 걸려 있으면 "결제수단을 먼저 바꿔 달라"는 예외를 던진다 */
    private void validateNoActiveFixedExpense(Long accountId, String action) {
        long activeCount = fixedExpenseService.countActiveByAccountId(accountId);
        if (activeCount > 0) {
            throw new BusinessException("이 계좌로 나가는 진행 중인 고정지출 " + activeCount + "건이 있어 " + action
                    + ". 고정지출의 결제수단을 먼저 바꿔 주세요.");
        }
    }
}
