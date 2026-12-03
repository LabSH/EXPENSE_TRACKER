package com.expenseTracker.expense.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 지출 등록/수정 요청 */
public record AddExpenseRequest(
        // 결제수단(선택). 본인 소유 여부와, 할부일 때 카드인지는 Service에서 검증
        Long accountId,

        @NotBlank(message = "카테고리는 필수입니다.")
        @Size(max = 30, message = "카테고리 코드가 올바르지 않습니다.")
        String categoryCd,

        @NotNull(message = "지출일자는 필수입니다.")
        LocalDate expenseDt,

        @NotNull(message = "금액은 필수입니다.")
        @Positive(message = "금액은 0보다 커야 합니다.")
        @Digits(integer = 13, fraction = 0, message = "금액은 원 단위로 입력해야 합니다.")
        BigDecimal amount,

        // 1=일시불. 허용 개월 수와 카드 여부는 Service에서 검증
        @NotNull(message = "할부 개월 수는 필수입니다.")
        @Min(value = 1, message = "지원하지 않는 할부 개월 수입니다.")
        @Max(value = 24, message = "지원하지 않는 할부 개월 수입니다.")
        Integer installmentMonths,

        @NotBlank(message = "가맹점명은 필수입니다.")
        @Size(max = 200, message = "가맹점명은 200자를 넘을 수 없습니다.")
        String merchantNm,

        @Size(max = 500, message = "메모는 500자를 넘을 수 없습니다.")
        String memo,

        // 첨부파일 그룹ID(선택) — 서버가 발급한 UUID 만 허용. 소유자 검증은 AttachFileService.validateGroupOwner
        @Pattern(regexp = "^$|^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$", message = "첨부파일 정보가 올바르지 않습니다.")
        String fileGroupId
) {}
