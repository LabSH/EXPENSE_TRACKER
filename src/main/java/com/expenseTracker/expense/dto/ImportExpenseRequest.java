package com.expenseTracker.expense.dto;

import com.expenseTracker.expense.parser.ShinhanCardStatementParser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 카드 이용내역 최종 등록 요청 (파일과 함께 multipart 의 payload 파트로 받는다) */
public record ImportExpenseRequest(
        @NotEmpty(message = "등록할 내역을 선택해 주세요.")
        @Size(max = ShinhanCardStatementParser.MAX_ROWS, message = "한 번에 2000건까지 등록할 수 있습니다.")
        List<@Valid ImportExpenseRowRequest> rows,

        // 처음 보는 카드의 연결 (없으면 null 또는 빈 목록)
        List<@Valid ImportCardMappingRequest> cardMappings
) {}
