package com.expenseTracker.fixedexpense.service;

import com.expenseTracker.account.repository.AccountRepository;
import com.expenseTracker.code.repository.CodeRepository;
import com.expenseTracker.fixedexpense.entity.FixedExpense;
import com.expenseTracker.fixedexpense.repository.FixedExpenseRepository;
import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 대시보드 추이용 기간 합계가 월 단건 계산(calculateMonthlyTotal)과 같은 값을 내는지 */
class FixedExpenseMonthlyTotalsTest {

    private static final String LOGIN_ID = "tester";
    private static final String USER_ID = "user-1";

    private FixedExpenseService fixedExpenseService;

    @BeforeEach
    void setUp() {
        FixedExpenseRepository repository = mock(FixedExpenseRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        User user = mock(User.class);
        when(user.getUserId()).thenReturn(USER_ID);
        when(userRepository.findByLoginIdAndDelAt(LOGIN_ID, "N")).thenReturn(Optional.of(user));

        when(repository.findByUserIdAndDelAtOrderByRgsDtDesc(USER_ID, "N")).thenReturn(List.of(
                fixed("EXPENSECYCLE_004", LocalDate.of(2026, 1, 31), null, 50_000),            // 매월 31일 (말일 보정)
                fixed("EXPENSECYCLE_005", LocalDate.of(2026, 5, 10), null, 30_000),            // 격월
                fixed("EXPENSECYCLE_002", LocalDate.of(2026, 7, 1), null, 10_000),             // 매주
                fixed("EXPENSECYCLE_004", LocalDate.of(2026, 3, 15), LocalDate.of(2026, 8, 15), 70_000), // 범위 중간에 종료
                fixed("EXPENSECYCLE_008", LocalDate.of(2026, 9, 20), null, 600_000)));         // 매년, 범위 끝에서 시작

        fixedExpenseService = new FixedExpenseService(repository, mock(AccountRepository.class), mock(CodeRepository.class), userRepository);
    }

    private static FixedExpense fixed(String cycleCd, LocalDate anchorDt, LocalDate endDt, long amount) {
        return FixedExpense.builder().userId(USER_ID).expenseCycleCd(cycleCd).anchorDt(anchorDt).endDt(endDt)
                .amount(BigDecimal.valueOf(amount)).delAt("N").build();
    }

    @Test
    void 기간_합계는_월별_단건_계산과_같다() {
        YearMonth from = YearMonth.of(2026, 5), to = YearMonth.of(2026, 10);

        Map<YearMonth, BigDecimal> totals = fixedExpenseService.calculateMonthlyTotals(LOGIN_ID, from, to);

        assertThat(totals.keySet()).containsExactly(
                YearMonth.of(2026, 5), YearMonth.of(2026, 6), YearMonth.of(2026, 7),
                YearMonth.of(2026, 8), YearMonth.of(2026, 9), YearMonth.of(2026, 10));
        totals.forEach((m, total) ->
                assertThat(total).as(m.toString()).isEqualByComparingTo(fixedExpenseService.calculateMonthlyTotal(LOGIN_ID, m)));
    }
}
