package com.expenseTracker.user.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 로그인한 사용자 본인의 정보 (비밀번호·내부ID 제외) */
public record MyInfoResponse(
        String loginId,
        String userNm,
        String nickname,
        String email,
        String roleNm,
        LocalDateTime joinedAt,
        List<MyConsentResponse> consents
) {}
