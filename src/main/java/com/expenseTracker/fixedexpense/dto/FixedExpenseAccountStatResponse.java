package com.expenseTracker.fixedexpense.dto;

import java.math.BigDecimal;

/**
 * 계좌별 고정지출 집계 1건. accountId 가 null 이면 '계좌 미지정' 고정지출의 집계다.
 * linkedCount 는 종료되지 않은 건수, monthlyTotal 은 이번 달 결제 예정액이다.
 */
public record FixedExpenseAccountStatResponse(
        Long accountId,
        long linkedCount,
        BigDecimal monthlyTotal
) {}
