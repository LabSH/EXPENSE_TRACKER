package com.expenseTracker.account.dto;

import com.expenseTracker.fixedexpense.dto.FixedExpenseAccountSummaryResponse;

import java.util.List;

/** 계좌·카드 화면 진입 데이터: 계좌 목록 + 결제수단별 고정지출 요약 */
public record AccountOverviewResponse(
        List<AccountResponse> accounts,
        FixedExpenseAccountSummaryResponse fixedExpenseSummary
) {}
