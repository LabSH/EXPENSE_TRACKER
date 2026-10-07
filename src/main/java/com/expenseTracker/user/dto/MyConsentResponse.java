package com.expenseTracker.user.dto;

import com.expenseTracker.user.entity.ConsentType;

import java.time.OffsetDateTime;

/** 동의 유형별 최신 동의 상태. 이력이 없으면 agreed·agreedAt 은 null */
public record MyConsentResponse(
        ConsentType consentType,
        String consentNm,
        Boolean agreed,
        OffsetDateTime agreedAt
) {}
