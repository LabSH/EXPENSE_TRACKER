package com.expenseTracker.dashboard.service;

import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.dashboard.dto.DashboardRecentResponse;
import com.expenseTracker.dashboard.dto.DashboardResponse;
import com.expenseTracker.expense.dto.ExpenseResponse;
import com.expenseTracker.expense.dto.ExpenseSummaryResponse;
import com.expenseTracker.income.dto.IncomeResponse;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 대시보드 조립 규칙 — 조회 가능한 월, 최근 내역 병합·정렬, 추이 구성 */
class DashboardServiceTest {

    private final DashboardService service = new DashboardService();
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 5);

    private static IncomeResponse income(long id, LocalDate dt, long amount) {
        return new IncomeResponse(id, "INCOMETYPE_001", "급여", null, null, dt, BigDecimal.valueOf(amount), "수입" + id, null, null);
    }

    private static ExpenseResponse expense(long id, LocalDate chargeDt, long chargeAmount, int no, int months) {
        return new ExpenseResponse(id, "CATEGORY_007", "식비", null, null, chargeDt, BigDecimal.valueOf(chargeAmount * months),
                months, no, chargeDt, BigDecimal.valueOf(chargeAmount), "지출" + id, null, null, null);
    }

    @Test
    void 이번달_이후는_조회할_수_없다() {
        assertThatCode(() -> service.validateYearMonth(YearMonth.now())).doesNotThrowAnyException();
        assertThatThrownBy(() -> service.validateYearMonth(YearMonth.now().plusMonths(1)))
                .isInstanceOf(BusinessException.class).hasMessage("이번 달 이후의 대시보드는 조회할 수 없습니다.");
    }

    @Test
    void 최근내역은_최신순_같은날은_지출먼저_오늘이후는_뺀다() {
        List<DashboardRecentResponse> recent = service.mergeRecent(
                List.of(income(1, TODAY, 3_000_000), income(2, TODAY.minusDays(2), 18_000)),
                List.of(expense(10, TODAY, 12_500, 1, 1), expense(11, TODAY.plusDays(20), 29_666, 2, 3), expense(12, TODAY.minusDays(1), 5_800, 1, 1)),
                TODAY);

        assertThat(recent).extracting(DashboardRecentResponse::kind, DashboardRecentResponse::id).containsExactly(
                org.assertj.core.groups.Tuple.tuple("EXPENSE", 10L),
                org.assertj.core.groups.Tuple.tuple("INCOME", 1L),
                org.assertj.core.groups.Tuple.tuple("EXPENSE", 12L),
                org.assertj.core.groups.Tuple.tuple("INCOME", 2L));
        assertThat(recent.get(1).installmentMonths()).isNull();
    }

    @Test
    void 최근내역은_10건까지() {
        List<IncomeResponse> incomes = IntStream.rangeClosed(1, 15).mapToObj(i -> income(i, TODAY.minusDays(i), 1000)).toList();

        assertThat(service.mergeRecent(incomes, List.of(), TODAY)).hasSize(10);
    }

    @Test
    void 추이는_오래된달부터_지출은_직접지출과_고정지출의_합() {
        YearMonth ym = YearMonth.of(2026, 10);
        Map<YearMonth, BigDecimal> incomes = new TreeMap<>(), directs = new TreeMap<>(), fixeds = new TreeMap<>();
        for (int i = 0; i < 6; i++) {
            YearMonth m = ym.minusMonths(5 - i);
            incomes.put(m, BigDecimal.valueOf(3_000_000 + i));
            directs.put(m, BigDecimal.valueOf(400_000));
            fixeds.put(m, BigDecimal.valueOf(1_000_000));
        }
        ExpenseSummaryResponse summary = new ExpenseSummaryResponse(BigDecimal.valueOf(400_000), BigDecimal.valueOf(1_000_000),
                BigDecimal.valueOf(1_400_000), BigDecimal.valueOf(350_000), BigDecimal.valueOf(3_000_005),
                BigDecimal.valueOf(2_000_005), BigDecimal.valueOf(1_600_005), BigDecimal.valueOf(20), List.of());

        DashboardResponse r = service.buildResponse(ym, incomes, directs, fixeds, summary, List.of());

        assertThat(r.trend()).extracting(t -> t.yearMonth()).containsExactly("2026-05", "2026-06", "2026-07", "2026-08", "2026-09", "2026-10");
        assertThat(r.trend().getLast().expense()).isEqualByComparingTo("1400000");
        assertThat(r.prevIncomeTotal()).isEqualByComparingTo("3000004");
        assertThat(r.incomeTotal()).isEqualByComparingTo("3000005");
    }
}
