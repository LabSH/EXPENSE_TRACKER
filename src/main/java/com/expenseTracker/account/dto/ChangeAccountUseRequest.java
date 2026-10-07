package com.expenseTracker.account.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 계좌·카드 사용여부 전환 요청 (Y=사용, N=미사용) */
public record ChangeAccountUseRequest(
        @NotBlank(message = "사용여부는 필수입니다.")
        @Pattern(regexp = "Y|N", message = "사용여부가 올바르지 않습니다.")
        String useAt
) {}
