package com.expenseTracker.fixedexpense.service;

import com.expenseTracker.account.entity.Account;
import com.expenseTracker.account.repository.AccountRepository;
import com.expenseTracker.account.service.AccountService;
import com.expenseTracker.code.repository.CodeRepository;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.fixedexpense.entity.FixedExpense;
import com.expenseTracker.fixedexpense.repository.FixedExpenseRepository;
import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 미사용 계좌와 고정지출 — 진행 중 건수는 화면의 종료 판정과 같고, 미사용 계좌에 진행 중 고정지출이 다시 생기지 않는다 */
class FixedExpenseAccountUseTest {

    private static final String LOGIN_ID = "tester";
    private static final String USER_ID = "user-1";
    private static final String CYCLE_MONTHLY = "EXPENSECYCLE_004";
    private static final LocalDate TODAY = LocalDate.now();
    private static final long UNUSED_ACCOUNT_ID = 3L;

    private FixedExpenseRepository fixedExpenseRepository;
    private FixedExpenseService fixedExpenseService;

    @BeforeEach
    void setUp() {
        fixedExpenseRepository = mock(FixedExpenseRepository.class);
        AccountRepository accountRepository = mock(AccountRepository.class);
        CodeRepository codeRepository = mock(CodeRepository.class);
        UserRepository userRepository = mock(UserRepository.class);

        User user = mock(User.class);
        when(user.getUserId()).thenReturn(USER_ID);
        when(userRepository.findByLoginIdAndDelAt(LOGIN_ID, "N")).thenReturn(Optional.of(user));
        when(codeRepository.findByIdGroupId(FixedExpenseService.EXPENSE_CYCLE_GROUP_ID)).thenReturn(List.of());
        when(accountRepository.findByAccountIdAndUserIdAndDelAt(UNUSED_ACCOUNT_ID, USER_ID, "N")).thenReturn(Optional.of(
                Account.builder().accountId(UNUSED_ACCOUNT_ID).userId(USER_ID)
                        .accountTypeCd(AccountService.ACCOUNT_TYPE_CARD).useAt("N").delAt("N").build()));

        fixedExpenseService = new FixedExpenseService(fixedExpenseRepository, accountRepository, codeRepository, userRepository);
    }

    private static FixedExpense fixedExpense(LocalDate anchorDt, LocalDate endDt) {
        return FixedExpense.builder().fixedExpenseId(1L).userId(USER_ID).accountId(UNUSED_ACCOUNT_ID)
                .expenseCycleCd(CYCLE_MONTHLY).anchorDt(anchorDt).endDt(endDt)
                .amount(BigDecimal.TEN).content("구독").delAt("N").build();
    }

    // 다음 결제일이 오늘+10일, 종료일이 오늘+5일 → 종료일이 안 지났어도 이미 끝난 건
    private static final LocalDate ANCHOR = TODAY.plusDays(10).minusMonths(3);
    private static final LocalDate END_BEFORE_NEXT_DUE = TODAY.plusDays(5);

    @Test
    void 진행중_건수는_다음_결제일이_종료일을_넘은_건을_세지_않는다() {
        when(fixedExpenseRepository.findByAccountIdAndDelAt(UNUSED_ACCOUNT_ID, "N")).thenReturn(List.of(
                fixedExpense(ANCHOR, END_BEFORE_NEXT_DUE),
                fixedExpense(ANCHOR, null)));

        assertThat(fixedExpenseService.countActiveByAccountId(UNUSED_ACCOUNT_ID)).isEqualTo(1);
    }

    @Test
    void 미사용_계좌를_둔_채_종료일을_비워_다시_진행시키면_거부한다() {
        FixedExpense ended = fixedExpense(ANCHOR, END_BEFORE_NEXT_DUE);
        when(fixedExpenseRepository.findById(1L)).thenReturn(Optional.of(ended));

        assertThatThrownBy(() -> fixedExpenseService.updateFixedExpense(LOGIN_ID, 1L, UNUSED_ACCOUNT_ID, "N", CYCLE_MONTHLY,
                null, ANCHOR, null, null, BigDecimal.TEN, "구독", null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("사용하지 않는 계좌는 선택할 수 없습니다.");
        assertThat(ended.getEndDt()).isEqualTo(END_BEFORE_NEXT_DUE);
    }

    @Test
    void 종료된_내역은_미사용_계좌를_그대로_두고_수정할_수_있다() {
        FixedExpense ended = fixedExpense(ANCHOR, END_BEFORE_NEXT_DUE);
        when(fixedExpenseRepository.findById(1L)).thenReturn(Optional.of(ended));

        fixedExpenseService.updateFixedExpense(LOGIN_ID, 1L, UNUSED_ACCOUNT_ID, "N", CYCLE_MONTHLY,
                null, ANCHOR, END_BEFORE_NEXT_DUE, null, BigDecimal.TEN, "구독(해지)", null);

        assertThat(ended.getContent()).isEqualTo("구독(해지)");
    }
}
