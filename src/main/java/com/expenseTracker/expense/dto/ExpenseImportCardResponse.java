package com.expenseTracker.expense.dto;

/** 파일에 나온 이용카드(3자리)별 매칭 결과. accountId 가 null 이면 화면에서 카드를 골라야 한다 */
public record ExpenseImportCardResponse(
        String cardMatchNo,
        int rowCount,
        Long accountId,
        String accountNm,
        boolean unusedAccount,
        // 연결된 카드의 주 사용 카테고리 — 이 번호 행의 카테고리 빈 칸을 채운다 (사용 중인 카테고리인지는 화면이 확인)
        String defaultCategoryCd
) {}
