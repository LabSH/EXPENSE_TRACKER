package com.expenseTracker.expense.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 등록할 행 1개. 금액·날짜 등 거래 값은 받지 않고, 서버가 파일을 다시 파싱한 값만 쓴다.
 * rowNo + approvalNo 로 미리보기 때와 같은 행인지 대조한다.
 */
public record ImportExpenseRowRequest(
        @NotNull(message = "행 번호가 없습니다.")
        Integer rowNo,

        @NotBlank(message = "승인번호가 없습니다.")
        @Pattern(regexp = "^[0-9]{1,20}$", message = "승인번호가 올바르지 않습니다.")
        String approvalNo,

        @NotBlank(message = "카테고리를 선택해 주세요.")
        @Size(max = 30, message = "카테고리 코드가 올바르지 않습니다.")
        String categoryCd
) {}
