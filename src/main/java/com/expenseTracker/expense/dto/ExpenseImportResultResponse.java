package com.expenseTracker.expense.dto;

/** 카드 이용내역 등록 결과. 그 사이 다른 곳에서 먼저 등록된 건은 오류 없이 중복으로 건너뛴다 */
public record ExpenseImportResultResponse(
        int addedCount,
        int skippedDuplicateCount,
        int mappedCardCount
) {}
