package com.expenseTracker.income.service;

import com.expenseTracker.account.entity.Account;
import com.expenseTracker.account.repository.AccountRepository;
import com.expenseTracker.account.service.AccountService;
import com.expenseTracker.code.repository.CodeRepository;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.income.dto.IncomeSummaryResponse;
import com.expenseTracker.income.entity.Income;
import com.expenseTracker.income.repository.IncomeRepository;
import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 수입 월 요약 집계와 입금계좌 검증 규칙 */
class IncomeServiceTest {

    private static final String LOGIN_ID = "tester";
    private static final String USER_ID = "user-1";

    private IncomeRepository incomeRepository;
    private AccountRepository accountRepository;
    private IncomeService incomeService;

    @BeforeEach
    void setUp() {
        incomeRepository = mock(IncomeRepository.class);
        accountRepository = mock(AccountRepository.class);
        CodeRepository codeRepository = mock(CodeRepository.class);
        UserRepository userRepository = mock(UserRepository.class);

        User user = mock(User.class);
        when(user.getUserId()).thenReturn(USER_ID);
        when(userRepository.findByLoginIdAndDelAt(LOGIN_ID, "N")).thenReturn(Optional.of(user));
        when(codeRepository.findByIdGroupId(IncomeService.INCOME_TYPE_GROUP_ID)).thenReturn(List.of());

        incomeService = new IncomeService(incomeRepository, accountRepository, codeRepository, userRepository);
    }

    private static Income income(String typeCd, long amount) {
        return Income.builder().userId(USER_ID).incomeTypeCd(typeCd)
                .incomeDt(LocalDate.of(2026, 10, 1)).amount(BigDecimal.valueOf(amount)).delAt("N").build();
    }

    @Test
    void 월요약은_해당월_전체를_종류별로_집계하고_고정지출을_뺀다() {
        YearMonth ym = YearMonth.of(2026, 10);
        when(incomeRepository.search(USER_ID, "N", ym.atDay(1), ym.atEndOfMonth(), "", null, ""))
                .thenReturn(List.of(income("A", 3_000_000), income("B", 500_000), income("A", 200_000)));
        when(incomeRepository.sumAmountBetween(USER_ID, "N", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30)))
                .thenReturn(BigDecimal.valueOf(3_100_000));

        IncomeSummaryResponse summary = incomeService.findMonthSummary(LOGIN_ID, ym, BigDecimal.valueOf(1_250_000));

        assertThat(summary.monthTotal()).isEqualByComparingTo("3700000");
        assertThat(summary.prevMonthTotal()).isEqualByComparingTo("3100000");
        assertThat(summary.afterFixedTotal()).isEqualByComparingTo("2450000");
        assertThat(summary.incomeTypes()).extracting(t -> t.incomeTypeCd()).containsExactly("A", "B");
        assertThat(summary.incomeTypes().getFirst().amount()).isEqualByComparingTo("3200000");
        assertThat(summary.incomeTypes().getFirst().count()).isEqualTo(2);
    }

    @Test
    void 계좌유형이_아니거나_타인_계좌면_저장하지_않는다() {
        when(accountRepository.findByAccountIdAndUserIdAndDelAt(9L, USER_ID, "N")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> incomeService.addIncome(LOGIN_ID, 9L, "A", LocalDate.of(2026, 10, 1),
                BigDecimal.TEN, "내용", null, null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("입금계좌를 찾을 수 없습니다.");
        verify(incomeRepository, never()).save(any());
    }

    @Test
    void 카드나_미사용_계좌는_입금계좌로_고를_수_없다() {
        when(accountRepository.findByAccountIdAndUserIdAndDelAt(7L, USER_ID, "N")).thenReturn(Optional.of(
                Account.builder().accountId(7L).userId(USER_ID).accountTypeCd(AccountService.ACCOUNT_TYPE_CARD).useAt("Y").delAt("N").build()));
        when(accountRepository.findByAccountIdAndUserIdAndDelAt(8L, USER_ID, "N")).thenReturn(Optional.of(
                Account.builder().accountId(8L).userId(USER_ID).accountTypeCd(AccountService.ACCOUNT_TYPE_BANK).useAt("N").delAt("N").build()));

        assertThatThrownBy(() -> incomeService.addIncome(LOGIN_ID, 7L, "A", LocalDate.of(2026, 10, 1), BigDecimal.TEN, "내용", null, null))
                .isInstanceOf(BusinessException.class).hasMessage("입금계좌를 찾을 수 없습니다.");
        assertThatThrownBy(() -> incomeService.addIncome(LOGIN_ID, 8L, "A", LocalDate.of(2026, 10, 1), BigDecimal.TEN, "내용", null, null))
                .isInstanceOf(BusinessException.class).hasMessage("사용하지 않는 계좌는 선택할 수 없습니다.");
        verify(incomeRepository, never()).save(any());
    }

    @Test
    void 입금계좌는_선택이라_없어도_저장된다() {
        incomeService.addIncome(LOGIN_ID, null, "A", LocalDate.of(2026, 10, 1), BigDecimal.TEN, "내용", null, null);

        verify(incomeRepository).save(any(Income.class));
        verify(accountRepository, never()).findByAccountIdAndUserIdAndDelAt(any(), any(), any());
        Mockito.verifyNoMoreInteractions(incomeRepository);
    }
}
