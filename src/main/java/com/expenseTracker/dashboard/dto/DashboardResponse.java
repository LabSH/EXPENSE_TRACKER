package com.expenseTracker.dashboard.dto;

import com.expenseTracker.expense.dto.ExpenseCategorySummaryResponse;

import java.math.BigDecimal;
import java.util.List;

/**
 * 대시보드 한 화면 분량 (선택한 월 기준).
 *  - 금액 요약(expenseTotal·availableTotal·remainingTotal·usageRate 등)은 지출 화면 월 요약과 같은 규칙으로 계산한 값이다
 *  - categories 는 전체 목록이고, 상위 5개 + '그 외' 묶음은 화면에서 한다
 *  - trend 는 선택한 월까지 최근 6개월, 오래된 달 → 선택한 달 순서
 * yearMonth 는 th:inline 과 JSON 직렬화 결과를 같게 하려고 'YYYY-MM' 문자열로 둔다.
 */
public record DashboardResponse(
        String yearMonth,
        BigDecimal incomeTotal,
        BigDecimal prevIncomeTotal,
        BigDecimal expenseTotal,
        BigDecimal prevExpenseTotal,
        BigDecimal fixedExpenseTotal,
        BigDecimal availableTotal,
        BigDecimal remainingTotal,
        BigDecimal usageRate,
        List<ExpenseCategorySummaryResponse> categories,
        List<DashboardRecentResponse> recent,
        List<DashboardTrendResponse> trend
) {}
