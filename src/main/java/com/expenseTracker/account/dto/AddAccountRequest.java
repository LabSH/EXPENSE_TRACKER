package com.expenseTracker.account.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 계좌·카드 등록/수정 요청 */
public record AddAccountRequest(
        @NotBlank(message = "계좌유형은 필수입니다.")
        @Size(max = 30, message = "계좌유형 코드가 올바르지 않습니다.")
        String accountTypeCd,

        @NotBlank(message = "계좌명은 필수입니다.")
        @Size(max = 50, message = "계좌명은 50자를 넘을 수 없습니다.")
        String accountNm,

        // 공통코드 ISSUER 그룹 코드(선택). 유효한 코드인지는 서비스에서 확인한다
        @Size(max = 30, message = "발급기관 코드가 올바르지 않습니다.")
        String issuerCd,

        // 카드번호 끝 4자리 중 앞 3자리(선택, 카드만). 빈 값을 허용하려고 (...)? 로 감싼다
        @Pattern(regexp = "^(\\d{3})?$", message = "카드번호 3자리는 숫자 3자리로 입력해 주세요.")
        String cardMatchNo,

        // 주 사용 카테고리(선택, 카드만) — 공통코드 CATEGORY. 유효한 코드인지는 서비스에서 확인한다
        @Size(max = 30, message = "카테고리 코드가 올바르지 않습니다.")
        String defaultCategoryCd,

        // 참고용 메모(선택). 민감정보는 입력하지 않도록 화면에서 안내한다
        @Size(max = 200, message = "메모는 200자를 넘을 수 없습니다.")
        String memo
) {}
