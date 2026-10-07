package com.expenseTracker.expense.dto;

import java.math.BigDecimal;

/** 월 요약의 카테고리별 합계(그 달 청구분 기준)·청구 건수 */
public record ExpenseCategorySummaryResponse(
        String categoryCd,
        String categoryNm,
        BigDecimal amount,
        long count
) {}
