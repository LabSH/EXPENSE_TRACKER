package com.expenseTracker.expense.service;

import com.expenseTracker.account.entity.Account;
import com.expenseTracker.account.repository.AccountRepository;
import com.expenseTracker.account.service.AccountService;
import com.expenseTracker.code.repository.CodeRepository;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.expense.dto.ConfirmedApproval;
import com.expenseTracker.expense.dto.ExpenseResponse;
import com.expenseTracker.expense.dto.ExpenseSummaryResponse;
import com.expenseTracker.expense.entity.Expense;
import com.expenseTracker.expense.repository.ExpenseRepository;
import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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

/** 할부 월 분할, 결제수단 규칙, 월 요약 계산 */
class ExpenseServiceTest {

    private static final String LOGIN_ID = "tester";
    private static final String USER_ID = "user-1";

    private ExpenseRepository expenseRepository;
    private AccountRepository accountRepository;
    private ExpenseService expenseService;

    @BeforeEach
    void setUp() {
        expenseRepository = mock(ExpenseRepository.class);
        accountRepository = mock(AccountRepository.class);
        CodeRepository codeRepository = mock(CodeRepository.class);
        UserRepository userRepository = mock(UserRepository.class);

        User user = mock(User.class);
        when(user.getUserId()).thenReturn(USER_ID);
        when(userRepository.findByLoginIdAndDelAt(LOGIN_ID, "N")).thenReturn(Optional.of(user));
        when(codeRepository.findByIdGroupId(ExpenseService.CATEGORY_GROUP_ID)).thenReturn(List.of());

        expenseService = new ExpenseService(expenseRepository, accountRepository, codeRepository, userRepository);
    }

    /** 사용자 소유 계좌 조회 결과를 준비한다 */
    private void givenAccount(long accountId, String accountTypeCd, String useAt) {
        when(accountRepository.findByAccountIdAndUserIdAndDelAt(accountId, USER_ID, "N")).thenReturn(Optional.of(
                Account.builder().accountId(accountId).userId(USER_ID).accountTypeCd(accountTypeCd).useAt(useAt).delAt("N").build()));
    }

    private static Expense expense(long id, LocalDate expenseDt, long amount, int months) {
        return Expense.builder().expenseId(id).userId(USER_ID).categoryCd("C").expenseDt(expenseDt)
                .amount(BigDecimal.valueOf(amount)).installmentMonths(months)
                .lastChargeDt(expenseDt.plusMonths(months - 1)).delAt("N").build();
    }

    private void givenMonth(YearMonth ym, List<Expense> expenses) {
        when(expenseRepository.searchCharging(USER_ID, "N", ExpenseService.EXPENSE_STATUS_CONFIRMED, ym.atDay(1), ym.atEndOfMonth(), "", null, ""))
                .thenReturn(expenses);
    }

    private ExpenseResponse rowIn(YearMonth ym, Expense e) {
        givenMonth(ym, List.of(e));
        return expenseService.searchExpenses(LOGIN_ID, ym, "", null, "").getFirst();
    }

    @Test
    void 할부는_매월_내림한_금액이고_끝전은_1회차에_붙는다() {
        Expense e = expense(1, LocalDate.of(2026, 8, 15), 89_000, 3);

        assertThat(rowIn(YearMonth.of(2026, 8), e).chargeAmount()).isEqualByComparingTo("29668");
        ExpenseResponse third = rowIn(YearMonth.of(2026, 10), e);
        assertThat(third.installmentNo()).isEqualTo(3);
        assertThat(third.chargeAmount()).isEqualByComparingTo("29666");
        assertThat(third.chargeDt()).isEqualTo(LocalDate.of(2026, 10, 15));
    }

    @Test
    void 말일_결제는_원결제일_기준으로_월말을_맞춘다() {
        Expense e = expense(1, LocalDate.of(2026, 1, 31), 30_000, 3);

        assertThat(rowIn(YearMonth.of(2026, 2), e).chargeDt()).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(rowIn(YearMonth.of(2026, 3), e).chargeDt()).isEqualTo(LocalDate.of(2026, 3, 31));
    }

    @Test
    void 등록시_마지막_청구일을_계산해_저장한다() {
        givenAccount(1L, AccountService.ACCOUNT_TYPE_CARD, "Y");

        expenseService.addExpense(LOGIN_ID, 1L, "C", LocalDate.of(2026, 1, 31), BigDecimal.valueOf(30_000), 3, "내용", null, null);

        ArgumentCaptor<Expense> saved = ArgumentCaptor.forClass(Expense.class);
        verify(expenseRepository).save(saved.capture());
        assertThat(saved.getValue().getLastChargeDt()).isEqualTo(LocalDate.of(2026, 3, 31));
    }

    @Test
    void 카드가_아니면_할부를_저장하지_않는다() {
        givenAccount(2L, AccountService.ACCOUNT_TYPE_BANK, "Y");

        assertThatThrownBy(() -> expenseService.addExpense(LOGIN_ID, 2L, "C", LocalDate.of(2026, 10, 1), BigDecimal.TEN, 3, "내용", null, null))
                .isInstanceOf(BusinessException.class).hasMessage("할부는 카드 결제일 때만 선택할 수 있습니다.");
        assertThatThrownBy(() -> expenseService.addExpense(LOGIN_ID, null, "C", LocalDate.of(2026, 10, 1), BigDecimal.TEN, 3, "내용", null, null))
                .isInstanceOf(BusinessException.class).hasMessage("할부는 카드 결제일 때만 선택할 수 있습니다.");
        verify(expenseRepository, never()).save(any());
    }

    @Test
    void 지원하지_않는_개월수와_타인_계좌는_거부한다() {
        assertThatThrownBy(() -> expenseService.addExpense(LOGIN_ID, 1L, "C", LocalDate.of(2026, 10, 1), BigDecimal.TEN, 7, "내용", null, null))
                .isInstanceOf(BusinessException.class).hasMessage("지원하지 않는 할부 개월 수입니다.");
        when(accountRepository.findByAccountIdAndUserIdAndDelAt(9L, USER_ID, "N")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> expenseService.addExpense(LOGIN_ID, 9L, "C", LocalDate.of(2026, 10, 1), BigDecimal.TEN, 1, "내용", null, null))
                .isInstanceOf(BusinessException.class).hasMessage("결제수단을 찾을 수 없습니다.");
    }

    @Test
    void 미사용_결제수단은_새로_고를_수_없다() {
        givenAccount(3L, AccountService.ACCOUNT_TYPE_CARD, "N");

        assertThatThrownBy(() -> expenseService.addExpense(LOGIN_ID, 3L, "C", LocalDate.of(2026, 10, 1), BigDecimal.TEN, 1, "내용", null, null))
                .isInstanceOf(BusinessException.class).hasMessage("사용하지 않는 결제수단은 선택할 수 없습니다.");
        verify(expenseRepository, never()).save(any());
    }

    @Test
    void 미사용_카드에_걸린_기존_할부는_카드를_그대로_두면_수정된다() {
        givenAccount(3L, AccountService.ACCOUNT_TYPE_CARD, "N");
        Expense e = expense(5, LocalDate.of(2026, 8, 15), 90_000, 3);
        e.setAccountId(3L);
        when(expenseRepository.findById(5L)).thenReturn(Optional.of(e));

        expenseService.updateExpense(LOGIN_ID, 5L, 3L, "C", LocalDate.of(2026, 8, 15), BigDecimal.valueOf(90_000), 3, "수정", null, null);

        assertThat(e.getMerchantNm()).isEqualTo("수정");
    }

    @Test
    void 수정에서_다른_미사용_결제수단으로_바꿀_수_없다() {
        givenAccount(3L, AccountService.ACCOUNT_TYPE_CARD, "N");
        Expense e = expense(5, LocalDate.of(2026, 8, 15), 90_000, 1);
        e.setAccountId(1L);
        when(expenseRepository.findById(5L)).thenReturn(Optional.of(e));

        assertThatThrownBy(() -> expenseService.updateExpense(LOGIN_ID, 5L, 3L, "C", LocalDate.of(2026, 8, 15), BigDecimal.TEN, 1, "수정", null, null))
                .isInstanceOf(BusinessException.class).hasMessage("사용하지 않는 결제수단은 선택할 수 없습니다.");
    }

    @Test
    void 월요약은_청구분과_고정지출_수입으로_남은금액과_사용률을_계산한다() {
        YearMonth oct = YearMonth.of(2026, 10);
        // 10월: 일시불 100,000 + 3개월 할부(8/15, 89,000)의 3회차 29,666
        givenMonth(oct, List.of(expense(1, LocalDate.of(2026, 10, 3), 100_000, 1), expense(2, LocalDate.of(2026, 8, 15), 89_000, 3)));
        givenMonth(oct.minusMonths(1), List.of(expense(2, LocalDate.of(2026, 8, 15), 89_000, 3)));

        ExpenseSummaryResponse s = expenseService.findMonthSummary(LOGIN_ID, oct,
                BigDecimal.valueOf(1_000_000), BigDecimal.valueOf(3_000_000));

        assertThat(s.expenseTotal()).isEqualByComparingTo("129666");
        assertThat(s.monthTotal()).isEqualByComparingTo("1129666");
        // 지난달 대비는 직접 지출끼리만 비교 (9월 = 할부 2회차 29,666)
        assertThat(s.prevExpenseTotal()).isEqualByComparingTo("29666");
        assertThat(s.availableTotal()).isEqualByComparingTo("2000000");
        assertThat(s.remainingTotal()).isEqualByComparingTo("1870334");
        assertThat(s.usageRate()).isEqualByComparingTo("6");
    }

    @Test
    void 수입이_고정지출_이하면_사용률은_null() {
        YearMonth oct = YearMonth.of(2026, 10);
        givenMonth(oct, List.of());
        givenMonth(oct.minusMonths(1), List.of());

        ExpenseSummaryResponse s = expenseService.findMonthSummary(LOGIN_ID, oct,
                BigDecimal.valueOf(500_000), BigDecimal.valueOf(500_000));

        assertThat(s.usageRate()).isNull();
    }

    @Test
    void 기간_청구분_합계는_할부를_월별로_나누고_범위밖_회차는_뺀다() {
        YearMonth from = YearMonth.of(2026, 9), to = YearMonth.of(2026, 11);
        // 8/15 3개월 할부(89,000) → 8월 29,668 / 9월 29,666 / 10월 29,666, 10/3 일시불 100,000
        when(expenseRepository.searchCharging(USER_ID, "N", ExpenseService.EXPENSE_STATUS_CONFIRMED, from.atDay(1), to.atEndOfMonth(), "", null, ""))
                .thenReturn(List.of(expense(1, LocalDate.of(2026, 8, 15), 89_000, 3), expense(2, LocalDate.of(2026, 10, 3), 100_000, 1)));

        var totals = expenseService.sumMonthlyCharges(LOGIN_ID, from, to);

        assertThat(totals.keySet()).containsExactly(YearMonth.of(2026, 9), YearMonth.of(2026, 10), YearMonth.of(2026, 11));
        assertThat(totals.get(YearMonth.of(2026, 9))).isEqualByComparingTo("29666");
        assertThat(totals.get(YearMonth.of(2026, 10))).isEqualByComparingTo("129666");
        assertThat(totals.get(YearMonth.of(2026, 11))).isEqualByComparingTo("0");
    }
    @Test
    void 확정_전환은_승인_건만_결제확정으로_바꾸고_금액_할부를_파일_값으로_맞춘다() {
        Expense approved = expense(1, LocalDate.of(2026, 12, 13), 44_000, 1);
        approved.setExpenseStatusCd(ExpenseService.EXPENSE_STATUS_APPROVED);
        approved.setCategoryCd("CATEGORY_007");
        Expense alreadyConfirmed = expense(2, LocalDate.of(2026, 12, 13), 5_000, 1);
        alreadyConfirmed.setExpenseStatusCd(ExpenseService.EXPENSE_STATUS_CONFIRMED);
        Expense deleted = expense(3, LocalDate.of(2026, 12, 13), 5_000, 1);
        deleted.setExpenseStatusCd(ExpenseService.EXPENSE_STATUS_APPROVED);
        deleted.setDelAt("Y");
        when(expenseRepository.findAllById(any())).thenReturn(List.of(approved, alreadyConfirmed, deleted));

        int count = expenseService.updateApprovedToConfirmed(LOGIN_ID, List.of(
                new ConfirmedApproval(1L, BigDecimal.valueOf(45_100), 3),
                new ConfirmedApproval(2L, BigDecimal.valueOf(9_999), 1),
                new ConfirmedApproval(3L, BigDecimal.valueOf(9_999), 1)));

        assertThat(count).isEqualTo(1);
        assertThat(approved.getExpenseStatusCd()).isEqualTo(ExpenseService.EXPENSE_STATUS_CONFIRMED);
        assertThat(approved.getAmount()).isEqualByComparingTo(BigDecimal.valueOf(45_100));
        assertThat(approved.getInstallmentMonths()).isEqualTo(3);
        assertThat(approved.getLastChargeDt()).isEqualTo(LocalDate.of(2027, 2, 13));
        assertThat(approved.getCategoryCd()).isEqualTo("CATEGORY_007");
        assertThat(alreadyConfirmed.getAmount()).isEqualByComparingTo(BigDecimal.valueOf(5_000));
        assertThat(deleted.getExpenseStatusCd()).isEqualTo(ExpenseService.EXPENSE_STATUS_APPROVED);
    }

    @Test
    void 수동_등록은_결제확정_상태다() {
        ArgumentCaptor<Expense> saved = ArgumentCaptor.forClass(Expense.class);

        expenseService.addExpense(LOGIN_ID, null, "C", LocalDate.of(2026, 12, 1), BigDecimal.TEN, 1, "가게", null, null);

        verify(expenseRepository).save(saved.capture());
        assertThat(saved.getValue().getExpenseStatusCd()).isEqualTo(ExpenseService.EXPENSE_STATUS_CONFIRMED);
    }
}
