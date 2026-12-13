package com.expenseTracker.expense.dto;


import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 카드 이용내역 업로드 미리보기의 1행.
 * approvalNo 는 화면에 보이지 않고, 최종 등록 요청에서 "미리보기와 같은 파일인지" 대조하는 데만 쓴다.
 */
public record ExpenseImportRowResponse(
        int rowNo,
        String approvalNo,
        LocalDate expenseDt,
        String cardMatchNo,
        Long accountId,
        String accountNm,
        // 미사용 카드에 매칭됨 — 과거 내역이라 등록은 허용하고 경고만 보인다
        boolean unusedAccount,
        String merchantNm,
        String bizTypeNm,
        String memo,
        BigDecimal amount,
        Integer installmentMonths,
        String usageType,
        // 매입구분이 승인 — 등록하면 지출이 아닌 승인내역으로 간다 (화면 칩 표시용)
        boolean approval,
        ExpenseImportRowStatus status,
        String statusMessage
) {}
