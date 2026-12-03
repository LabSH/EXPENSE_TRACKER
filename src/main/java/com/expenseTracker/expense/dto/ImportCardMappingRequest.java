package com.expenseTracker.expense.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 처음 보는 이용카드(3자리)를 내 카드 계좌에 연결. 등록 시 그 계좌에 발급기관·3자리를 저장해 다음부터 자동 매칭한다.
 * replaceExisting 은 계좌에 이미 다른 번호(재발급 전 번호 등)가 있을 때 덮어쓰기를 사용자가 확인했다는 표시.
 */
public record ImportCardMappingRequest(
        @NotBlank(message = "카드번호 3자리가 없습니다.")
        @Pattern(regexp = "^[0-9]{3}$", message = "카드번호 3자리가 올바르지 않습니다.")
        String cardMatchNo,

        @NotNull(message = "연결할 카드를 선택해 주세요.")
        Long accountId,

        boolean replaceExisting
) {}
