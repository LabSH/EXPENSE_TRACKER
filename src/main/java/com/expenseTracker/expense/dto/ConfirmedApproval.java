package com.expenseTracker.expense.dto;

import java.math.BigDecimal;

/**
 * 카드 이용내역 업로드에서 승인 상태로 등록돼 있던 지출을 결제확정으로 전환할 1건 (ExpenseService.updateApprovedToConfirmed 입력).
 * 해외결제 환율·주유 선승인처럼 확정 금액이 승인 금액과 다를 수 있어 금액·할부도 파일 값으로 맞춘다. 카테고리·메모는 유지한다.
 */
public record ConfirmedApproval(
        Long expenseId,
        BigDecimal amount,
        int installmentMonths
) {}
