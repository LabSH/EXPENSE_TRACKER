package com.expenseTracker.dashboard.facade;

import com.expenseTracker.dashboard.dto.DashboardRecentResponse;
import com.expenseTracker.dashboard.dto.DashboardResponse;
import com.expenseTracker.dashboard.service.DashboardService;
import com.expenseTracker.expense.dto.ExpenseSummaryResponse;
import com.expenseTracker.expense.service.ExpenseService;
import com.expenseTracker.fixedexpense.service.FixedExpenseService;
import com.expenseTracker.income.service.IncomeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/**
 * 대시보드 화면에 필요한 수입·지출·고정지출 조회를 조합한다 (조회 전용).
 * 6개월 추이는 도메인마다 기간 조회 1번으로 읽어 월별로 나누므로, 개월 수가 늘어도 쿼리 수는 그대로다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardFacade {

    private static final int TREND_MONTHS = 6;

    private final DashboardService dashboardService;
    private final IncomeService incomeService;
    private final ExpenseService expenseService;
    private final FixedExpenseService fixedExpenseService;

    /** 선택한 월의 대시보드 — 요약·카테고리·최근 내역·최근 6개월 추이 */
    public DashboardResponse findDashboard(String loginId, YearMonth yearMonth) {
        dashboardService.validateYearMonth(yearMonth);
        YearMonth from = yearMonth.minusMonths(TREND_MONTHS - 1);

        Map<YearMonth, BigDecimal> incomes = incomeService.sumMonthlyTotals(loginId, from, yearMonth);
        Map<YearMonth, BigDecimal> directs = expenseService.sumMonthlyCharges(loginId, from, yearMonth);
        Map<YearMonth, BigDecimal> fixeds = fixedExpenseService.calculateMonthlyTotals(loginId, from, yearMonth);

        // 금액 요약·카테고리는 지출 화면 월 요약을 그대로 써서 두 화면 숫자가 항상 같게 한다
        ExpenseSummaryResponse summary = expenseService.findMonthSummary(loginId, yearMonth, fixeds.get(yearMonth), incomes.get(yearMonth));
        List<DashboardRecentResponse> recent = dashboardService.mergeRecent(
                incomeService.searchIncomes(loginId, yearMonth, "", null, ""),
                expenseService.searchExpenses(loginId, yearMonth, "", null, ""),
                LocalDate.now());

        return dashboardService.buildResponse(yearMonth, incomes, directs, fixeds, summary, recent);
    }
}
