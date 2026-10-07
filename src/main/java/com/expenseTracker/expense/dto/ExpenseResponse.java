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
        String content,
        String memo,
        String fileGroupId
) {}
