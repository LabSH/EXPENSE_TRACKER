package com.expenseTracker.expense.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 업로드 검증을 통과해 지출로 등록할 1건 (ExpenseService.addImportedExpenses 입력) */
public record ImportedExpense(
        Long accountId,
        String categoryCd,
        LocalDate expenseDt,
        BigDecimal amount,
        int installmentMonths,
        String merchantNm,
        String bizTypeNm,
        String memo,
        String approvalNo,
        // 매입구분 승인이면 EXPENSESTATUS_001(승인내역), 결제확정이면 EXPENSESTATUS_002
        String expenseStatusCd
) {}
