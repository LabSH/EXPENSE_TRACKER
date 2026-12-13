package com.expenseTracker.account.dto;

import java.time.LocalDateTime;

/** 계좌·카드 1건 응답. 화면의 아이콘·색상은 accountTypeCd 로 결정한다 */
public record AccountResponse(
        Long accountId,
        String accountTypeCd,
        String accountTypeNm,
        String accountNm,
        String issuerCd,
        // 발급기관 코드명 (코드를 못 찾으면 null — 드롭다운 라벨에 코드ID가 찍히지 않도록)
        String issuerNm,
        // 카드번호 끝 4자리 중 앞 3자리 (카드 이용내역 업로드 매칭용, 카드만)
        String cardMatchNo,
        // 주 사용 카테고리 (카드만, 엑셀 업로드 기본 카테고리). 코드명을 못 찾으면 null
        String defaultCategoryCd,
        String defaultCategoryNm,
        String memo,
        LocalDateTime rgsDt,
        // Y=사용, N=미사용(만료 카드·해지 계좌). 미사용은 새 내역 입력에서 고를 수 없다
        String useAt
) {}
