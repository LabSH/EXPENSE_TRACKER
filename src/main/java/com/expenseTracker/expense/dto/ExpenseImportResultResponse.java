package com.expenseTracker.expense.dto;

/** 카드 이용내역 등록 결과. 그 사이 다른 곳에서 먼저 등록된 건은 오류 없이 중복으로 건너뛴다 */
public record ExpenseImportResultResponse(
        int addedCount,
        // addedCount 중 승인 상태로 등록돼 승인내역에만 보이는 건수
        int approvalCount,
        // 승인내역에 있던 건을 결제확정으로 전환한 건수
        int confirmedCount,
        int skippedDuplicateCount,
        int mappedCardCount
) {}
