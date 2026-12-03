package com.expenseTracker.expense.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 월 목록의 행 1개 = 원 지출 1건의 "그 달 회차".
 * amount 는 원 결제 총액, chargeAmount 는 그 달 청구분. 일시불이면 installmentNo=1, chargeAmount=amount.
 */
public record ExpenseResponse(
        Long expenseId,
        String categoryCd,
        String categoryNm,
        Long accountId,
        String accountNm,
        LocalDate expenseDt,
        BigDecimal amount,
        Integer installmentMonths,
        Integer installmentNo,
        LocalDate chargeDt,
        BigDecimal chargeAmount,
        String merchantNm,
        // 업종명 (카드 이용내역 업로드로 들어온 건만 값이 있을 수 있다)
        String bizTypeNm,
        String memo,
        String fileGroupId
) {}
