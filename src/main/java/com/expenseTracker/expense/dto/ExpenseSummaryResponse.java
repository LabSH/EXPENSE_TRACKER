package com.expenseTracker.expense.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 지출 화면 우측 패널의 월 요약. 목록 검색 조건과 무관하게 해당 월 전체 기준이다.
 *  - expenseTotal: 직접 입력한 지출의 그 달 청구분 합계 (할부는 월 분할분)
 *  - fixedExpenseTotal: 현재 등록된 고정지출로 계산한 그 달 결제 예정 합계 (이력 아님)
 *  - monthTotal = expenseTotal + fixedExpenseTotal (참고용으로 작게 표시)
 *  - prevExpenseTotal: 지난달 직접 지출 청구분 합계. 지난달 대비는 고정지출을 빼고 직접 지출끼리만 비교한다
 *  - availableTotal = 수입 − 고정지출, remainingTotal = 수입 − 고정지출 − 지출
 *  - usageRate = expenseTotal / availableTotal × 100. availableTotal 이 0 이하면 null
 */
public record ExpenseSummaryResponse(
        BigDecimal expenseTotal,
        BigDecimal fixedExpenseTotal,
        BigDecimal monthTotal,
        BigDecimal prevExpenseTotal,
        BigDecimal incomeTotal,
        BigDecimal availableTotal,
        BigDecimal remainingTotal,
        BigDecimal usageRate,
        List<ExpenseCategorySummaryResponse> categories
) {}
