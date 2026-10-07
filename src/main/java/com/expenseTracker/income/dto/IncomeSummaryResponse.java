package com.expenseTracker.income.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 수입 화면 우측 패널의 월 요약. 목록 검색 조건과 무관하게 해당 월 전체 기준이다.
 * fixedExpenseTotal 은 현재 등록된 고정지출로 계산한 그 달의 결제 예정 합계(이력 아님).
 */
public record IncomeSummaryResponse(
        BigDecimal monthTotal,
        BigDecimal prevMonthTotal,
        BigDecimal fixedExpenseTotal,
        BigDecimal afterFixedTotal,
        List<IncomeTypeSummaryResponse> incomeTypes
) {}
