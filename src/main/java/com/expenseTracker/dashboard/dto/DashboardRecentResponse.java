package com.expenseTracker.dashboard.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 최근 내역 한 줄 (수입·지출 통합).
 *  - 수입: date=소득일자, typeCd/typeNm=소득종류, amount=금액, 할부 필드는 null
 *  - 지출: date=그 달 청구일, typeCd/typeNm=카테고리, amount=그 달 청구분, 할부면 회차/개월 수
 */
public record DashboardRecentResponse(
        String kind,
        Long id,
        LocalDate date,
        String typeCd,
        String typeNm,
        String content,
        BigDecimal amount,
        Integer installmentNo,
        Integer installmentMonths
) {}
