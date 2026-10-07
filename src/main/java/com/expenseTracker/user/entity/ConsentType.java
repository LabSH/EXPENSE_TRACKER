package com.expenseTracker.user.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ConsentType {
    TERMS("이용약관"),
    PRIVACY("개인정보 수집·이용"),
    MARKETING("마케팅 수신");

    /** 화면 표시명 */
    private final String label;
}
