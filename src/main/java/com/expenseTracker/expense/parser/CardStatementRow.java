package com.expenseTracker.expense.parser;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 카드 이용내역 엑셀 1행의 파싱 결과. 카드사와 무관한 형태로 둔다.
 * 읽지 못한 값은 null 이고, 그 이유는 parseError 에 담긴다 (null 이면 정상).
 *
 * @param rowNo             엑셀 행 번호 (1부터, 화면 표시·요청 대조용)
 * @param cardMatchNo       이용카드의 숫자 3자리 (카드번호 끝 4자리 중 앞 3자리)
 * @param memo              사용자가 추가한 '메모' 열 (선택, 없거나 비면 null)
 * @param purchaseType      매입구분 원문 (승인/결제확정)
 * @param usageType         이용구분 원문 (일시불/해외일시불/할부...)
 * @param installmentMonths 이용구분에서 읽은 할부 개월 수 (1=일시불, 읽지 못하면 null)
 * @param cancelStatus      취소상태 원문 (값이 있으면 취소된 거래)
 */
public record CardStatementRow(
        int rowNo,
        LocalDate expenseDt,
        String cardMatchNo,
        String merchantNm,
        String bizTypeNm,
        String memo,
        String approvalNo,
        BigDecimal amount,
        String purchaseType,
        String usageType,
        Integer installmentMonths,
        String cancelStatus,
        String parseError
) {}
