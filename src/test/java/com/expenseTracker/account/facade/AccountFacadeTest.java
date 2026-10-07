package com.expenseTracker.account.facade;

import com.expenseTracker.account.service.AccountService;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.expense.service.ExpenseService;
import com.expenseTracker.fixedexpense.service.FixedExpenseService;
import com.expenseTracker.income.service.IncomeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 계좌 삭제·사용여부 전환 — 본인 확인이 먼저, 진행 중 고정지출이 있으면 막는다 */
class AccountFacadeTest {

    private AccountService accountService;
    private FixedExpenseService fixedExpenseService;
    private IncomeService incomeService;
    private ExpenseService expenseService;
    private AccountFacade facade;

    @BeforeEach
    void setUp() {
        accountService = mock(AccountService.class);
        fixedExpenseService = mock(FixedExpenseService.class);
        incomeService = mock(IncomeService.class);
        expenseService = mock(ExpenseService.class);
        facade = new AccountFacade(accountService, fixedExpenseService, incomeService, expenseService);
    }

    @Test
    void 남의_계좌면_사용여부를_확인하지_않고_찾을_수_없다고_한다() {
        doThrow(new BusinessException("계좌를 찾을 수 없습니다."))
                .when(accountService).validateOwnedAccount("tester", 99L);

        assertThatThrownBy(() -> facade.deleteAccount("tester", 99L))
                .isInstanceOf(BusinessException.class)
                .hasMessage("계좌를 찾을 수 없습니다.");
        verifyNoInteractions(fixedExpenseService, incomeService, expenseService);
        verify(accountService, never()).deleteAccount(anyString(), anyLong());
    }

    @Test
    void 본인_계좌라도_지출에서_쓰이면_삭제를_막는다() {
        when(expenseService.isAccountInUse(1L)).thenReturn(true);

        assertThatThrownBy(() -> facade.deleteAccount("tester", 1L))
                .isInstanceOf(BusinessException.class)
                .hasMessage("이 계좌를 사용한 지출 내역이 있어 삭제할 수 없습니다. 더 이상 쓰지 않는다면 미사용으로 바꿔 주세요.");
        verify(accountService).validateOwnedAccount("tester", 1L);
        verify(accountService, never()).deleteAccount(any(), any());
    }

    @Test
    void 본인_계좌이고_쓰이지_않으면_삭제한다() {
        facade.deleteAccount("tester", 1L);

        verify(accountService).deleteAccount("tester", 1L);
    }

    @Test
    void 진행중_고정지출이_있으면_삭제를_막고_결제수단_변경을_안내한다() {
        when(fixedExpenseService.countActiveByAccountId(1L)).thenReturn(2L);

        assertThatThrownBy(() -> facade.deleteAccount("tester", 1L))
                .isInstanceOf(BusinessException.class)
                .hasMessage("이 계좌로 나가는 진행 중인 고정지출 2건이 있어 삭제할 수 없습니다. 고정지출의 결제수단을 먼저 바꿔 주세요.");
    }

    @Test
    void 지난_내역만_있으면_미사용_전환을_안내한다() {
        when(incomeService.isAccountInUse(1L)).thenReturn(true);

        assertThatThrownBy(() -> facade.deleteAccount("tester", 1L))
                .isInstanceOf(BusinessException.class)
                .hasMessage("이 계좌를 사용한 수입 내역이 있어 삭제할 수 없습니다. 더 이상 쓰지 않는다면 미사용으로 바꿔 주세요.");
    }

    @Test
    void 진행중_고정지출이_있으면_미사용으로_바꿀_수_없다() {
        when(fixedExpenseService.countActiveByAccountId(1L)).thenReturn(1L);

        assertThatThrownBy(() -> facade.changeAccountUse("tester", 1L, "N"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("미사용으로 바꿀 수 없습니다");
        verify(accountService, never()).changeUseAt(any(), any(), any());
    }

    @Test
    void 다시_사용으로_바꿀_때는_고정지출을_확인하지_않는다() {
        facade.changeAccountUse("tester", 1L, "Y");

        verify(accountService).validateOwnedAccount("tester", 1L);
        verifyNoInteractions(fixedExpenseService);
        verify(accountService).changeUseAt("tester", 1L, "Y");
    }

    @Test
    void 남의_계좌는_사용여부를_바꿀_수_없다() {
        doThrow(new BusinessException("계좌를 찾을 수 없습니다."))
                .when(accountService).validateOwnedAccount("tester", 99L);

        assertThatThrownBy(() -> facade.changeAccountUse("tester", 99L, "N"))
                .isInstanceOf(BusinessException.class)
                .hasMessage("계좌를 찾을 수 없습니다.");
        verifyNoInteractions(fixedExpenseService);
    }
}
