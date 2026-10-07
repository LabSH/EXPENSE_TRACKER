package com.expenseTracker.fixedexpense.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 계좌·카드 화면 우측 상단 요약.
 * monthlyTotal 은 고정지출 화면 요약의 monthlyTotal(이번 달 결제 예정)과 같은 값이다.
 * accounts 는 monthlyTotal 내림차순이다.
 */
public record FixedExpenseAccountSummaryResponse(
        BigDecimal monthlyTotal,
        List<FixedExpenseAccountStatResponse> accounts
) {}
