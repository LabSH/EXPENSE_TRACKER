package com.expenseTracker.fixedexpense.service;

import com.expenseTracker.account.repository.AccountRepository;
import com.expenseTracker.code.repository.CodeRepository;
import com.expenseTracker.fixedexpense.dto.FixedExpenseAccountStatResponse;
import com.expenseTracker.fixedexpense.dto.FixedExpenseAccountSummaryResponse;
import com.expenseTracker.fixedexpense.entity.FixedExpense;
import com.expenseTracker.fixedexpense.repository.FixedExpenseRepository;
import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 계좌·카드 화면의 계좌별 고정지출 집계 규칙 */
class FixedExpenseServiceTest {

    private static final String LOGIN_ID = "tester";
    private static final String USER_ID = "user-1";
    private static final String CYCLE_MONTHLY = "EXPENSECYCLE_004";
    private static final String CYCLE_YEARLY = "EXPENSECYCLE_008";

    // 집계는 LocalDate.now() 기준이므로 픽스처도 오늘을 기준으로 만든다
    private static final LocalDate MONTH_START = LocalDate.now().withDayOfMonth(1);

    private FixedExpenseRepository fixedExpenseRepository;
    private FixedExpenseService fixedExpenseService;

    @BeforeEach
    void setUp() {
        fixedExpenseRepository = mock(FixedExpenseRepository.class);
        CodeRepository codeRepository = mock(CodeRepository.class);
        UserRepository userRepository = mock(UserRepository.class);

        User user = mock(User.class);
        when(user.getUserId()).thenReturn(USER_ID);
        when(userRepository.findByLoginIdAndDelAt(LOGIN_ID, "N")).thenReturn(Optional.of(user));
        when(codeRepository.findByIdGroupId(FixedExpenseService.EXPENSE_CYCLE_GROUP_ID)).thenReturn(List.of());

        fixedExpenseService = new FixedExpenseService(fixedExpenseRepository, mock(AccountRepository.class), codeRepository, userRepository);
    }

    private static FixedExpense fixedExpense(Long accountId, String cycleCd, LocalDate anchorDt, LocalDate endDt, long amount) {
        return FixedExpense.builder().userId(USER_ID).accountId(accountId).expenseCycleCd(cycleCd)
                .anchorDt(anchorDt).endDt(endDt).amount(BigDecimal.valueOf(amount)).delAt("N").build();
    }

    private void givenFixedExpenses(List<FixedExpense> list) {
        when(fixedExpenseRepository.findByUserIdAndDelAtOrderByRgsDtDesc(USER_ID, "N")).thenReturn(list);
        when(fixedExpenseRepository.search(USER_ID, "N", "", null, "")).thenReturn(list);
    }

    private static FixedExpenseAccountStatResponse statOf(FixedExpenseAccountSummaryResponse summary, Long accountId) {
        return summary.accounts().stream().filter(s -> Objects.equals(s.accountId(), accountId)).findFirst().orElseThrow();
    }

    @Test
    void 계좌별_합계의_전체값은_고정지출_화면_결제예정과_같다() {
        givenFixedExpenses(List.of(
                fixedExpense(1L, CYCLE_MONTHLY, MONTH_START.minusMonths(2), null, 55_000),
                fixedExpense(1L, CYCLE_MONTHLY, MONTH_START.minusMonths(1), null, 17_000),
                fixedExpense(2L, CYCLE_MONTHLY, MONTH_START.minusMonths(3), null, 300_000),
                fixedExpense(null, CYCLE_MONTHLY, MONTH_START.minusMonths(1), null, 9_900)));

        FixedExpenseAccountSummaryResponse summary = fixedExpenseService.findAccountSummary(LOGIN_ID);
        BigDecimal upcomingTotal = fixedExpenseService.findUpcoming(LOGIN_ID, "", null, "").summary().monthlyTotal();

        assertThat(summary.monthlyTotal()).isEqualByComparingTo(upcomingTotal).isEqualByComparingTo("381900");
        assertThat(summary.accounts()).extracting(FixedExpenseAccountStatResponse::accountId).containsExactly(2L, 1L, null);
        assertThat(statOf(summary, 1L).linkedCount()).isEqualTo(2);
        assertThat(statOf(summary, 1L).monthlyTotal()).isEqualByComparingTo("72000");
    }

    @Test
    void 종료된_고정지출은_연결건수에서_빠지고_이번달_결제가_없으면_금액은_0이다() {
        givenFixedExpenses(List.of(
                // 종료일이 지난 매월 항목 → 집계 행 자체가 생기지 않음
                fixedExpense(1L, CYCLE_MONTHLY, MONTH_START.minusMonths(6), MONTH_START.minusMonths(1), 10_000),
                // 6개월 전 기준 매년 항목 → 연결 1건, 이번 달 결제 없음
                fixedExpense(2L, CYCLE_YEARLY, MONTH_START.minusMonths(6), null, 120_000)));

        FixedExpenseAccountSummaryResponse summary = fixedExpenseService.findAccountSummary(LOGIN_ID);

        assertThat(summary.accounts()).extracting(FixedExpenseAccountStatResponse::accountId).containsExactly(2L);
        assertThat(statOf(summary, 2L).linkedCount()).isEqualTo(1);
        assertThat(statOf(summary, 2L).monthlyTotal()).isEqualByComparingTo("0");
        assertThat(summary.monthlyTotal()).isEqualByComparingTo("0");
    }
}
