package com.expenseTracker.expense.dto;

/**
 * 카드 연결 드롭다운 옵션 — 사용 중인 카드 유형 계좌만.
 * 이미 다른 발급기관·3자리가 있으면 화면이 덮어쓰기 확인을 띄우는 데 쓴다.
 */
public record ExpenseImportCardAccountResponse(
        Long accountId,
        String accountNm,
        String issuerCd,
        String issuerNm,
        String cardMatchNo
) {}
