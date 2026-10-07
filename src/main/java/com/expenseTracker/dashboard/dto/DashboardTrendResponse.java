package com.expenseTracker.dashboard.dto;

import java.math.BigDecimal;

/** 월별 추이 한 점. expense = directExpense(직접 지출 청구분) + 그 달 고정지출 */
public record DashboardTrendResponse(
        String yearMonth,
        BigDecimal income,
        BigDecimal directExpense,
        BigDecimal expense
) {}
