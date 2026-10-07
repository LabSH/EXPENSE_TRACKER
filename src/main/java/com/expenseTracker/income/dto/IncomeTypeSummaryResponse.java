package com.expenseTracker.income.dto;

import java.math.BigDecimal;

/** 월 요약의 소득종류별 합계·건수 */
public record IncomeTypeSummaryResponse(
        String incomeTypeCd,
        String incomeTypeNm,
        BigDecimal amount,
        long count
) {}
