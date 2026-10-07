package com.expenseTracker.income.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 수입 목록·상세 응답. accountNm·incomeTypeNm 은 서버에서 채운 표시용 이름 */
public record IncomeResponse(
        Long incomeId,
        String incomeTypeCd,
        String incomeTypeNm,
        Long accountId,
        String accountNm,
        LocalDate incomeDt,
        BigDecimal amount,
        String content,
        String memo,
        String fileGroupId
) {}
