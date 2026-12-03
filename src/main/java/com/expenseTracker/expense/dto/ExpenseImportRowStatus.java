package com.expenseTracker.expense.dto;

/**
 * 카드 이용내역 업로드 미리보기의 행 상태. 선언 순서가 판정 우선순위다 (위에 걸리면 아래는 보지 않는다).
 * READY 와 NEED_MAPPING(카드를 연결한 뒤)만 등록할 수 있다.
 */
public enum ExpenseImportRowStatus {
    /** 거래일·이용카드·가맹점명·승인번호·금액을 읽지 못함 */
    INVALID,
    /** 취소상태에 값이 있음 (부분취소 포함) */
    CANCELED,
    /** 매입구분이 결제확정이 아님 (승인 건은 다음 달 파일에 결제확정으로 다시 나온다) */
    NOT_CONFIRMED,
    /** 지원하지 않는 이용구분·할부 개월, 0원 이하 금액 */
    UNSUPPORTED,
    /** 이미 등록된 거래이거나 파일 안에서 같은 거래가 앞서 나옴 */
    DUPLICATE,
    /** 이용카드 3자리에 연결된 카드 계좌가 없음 — 화면에서 카드를 고르면 등록 가능 */
    NEED_MAPPING,
    /** 등록 가능 */
    READY
}
