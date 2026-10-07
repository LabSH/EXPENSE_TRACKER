package com.expenseTracker.income.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 수입 등록/수정 요청 */
public record AddIncomeRequest(
        // 입금계좌(선택). 본인 소유이면서 계좌유형이 '계좌'인지는 Service에서 검증
        Long accountId,

        @NotBlank(message = "소득종류는 필수입니다.")
        @Size(max = 30, message = "소득종류 코드가 올바르지 않습니다.")
        String incomeTypeCd,

        // 수입은 실제로 들어온 돈만 기록한다 — 오늘 이후 날짜는 받지 않는다
        @NotNull(message = "소득일자는 필수입니다.")
        @PastOrPresent(message = "소득일자는 오늘 이후로 지정할 수 없습니다.")
        LocalDate incomeDt,

        @NotNull(message = "금액은 필수입니다.")
        @Positive(message = "금액은 0보다 커야 합니다.")
        BigDecimal amount,

        @NotBlank(message = "내용은 필수입니다.")
        @Size(max = 200, message = "내용은 200자를 넘을 수 없습니다.")
        String content,

        @Size(max = 500, message = "메모는 500자를 넘을 수 없습니다.")
        String memo,

        // 첨부파일 그룹ID(선택) — 서버가 발급한 UUID 만 허용. 소유자 검증은 AttachFileService.validateGroupOwner
        @Pattern(regexp = "^$|^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$", message = "첨부파일 정보가 올바르지 않습니다.")
        String fileGroupId
) {}
