package com.expenseTracker.expense.parser;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 카드사별 이용내역 엑셀 파서. 카드사마다 엑셀 형식이 달라 구현체를 하나씩 둔다.
 * 구현체를 @Component 로 등록하면 지출 화면 '엑셀 업로드'의 카드사 선택 목록에 자동으로 나타난다 (ExpenseFacade).
 * 파싱만 하고 DB 는 보지 않는다. 상태 판정(결제확정·취소·중복 등)은 ExpenseImportService 가 한다.
 */
public interface CardStatementParser {

    /** 업로드 파일 최대 크기 */
    long MAX_FILE_SIZE = 5L * 1024 * 1024;

    /** 한 번에 올릴 수 있는 최대 행 수 — 등록 요청 DTO(ImportExpenseRequest)도 이 값을 쓴다 */
    int MAX_ROWS = 2000;

    /** 이 형식을 내는 카드사의 발급기관 공통코드 (ISSUER 그룹, 카드 계좌 매칭 키의 일부) */
    String issuerCd();

    /** 업로드 파일을 열어 데이터 행을 읽는다. 형식이 맞지 않으면 BusinessException */
    List<CardStatementRow> parse(MultipartFile file);
}
