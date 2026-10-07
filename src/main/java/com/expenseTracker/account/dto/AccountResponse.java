package com.expenseTracker.account.dto;

import java.time.LocalDateTime;

/** 계좌·카드 1건 응답. 화면의 아이콘·색상은 accountTypeCd 로 결정한다 */
public record AccountResponse(
        Long accountId,
        String accountTypeCd,
        String accountTypeNm,
        String accountNm,
        String issuerNm,
        String memo,
        LocalDateTime rgsDt,
        // Y=사용, N=미사용(만료 카드·해지 계좌). 미사용은 새 내역 입력에서 고를 수 없다
        String useAt
) {}
