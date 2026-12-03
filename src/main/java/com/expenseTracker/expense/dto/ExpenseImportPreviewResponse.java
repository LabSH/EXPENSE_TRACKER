package com.expenseTracker.expense.dto;

import java.util.List;

/** 카드 이용내역 업로드 미리보기 (DB 쓰기 없음) */
public record ExpenseImportPreviewResponse(
        List<ExpenseImportRowResponse> rows,
        List<ExpenseImportCardResponse> cards,
        List<ExpenseImportCardAccountResponse> cardAccounts
) {}
