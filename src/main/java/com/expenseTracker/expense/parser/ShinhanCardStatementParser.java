package com.expenseTracker.expense.parser;

import com.expenseTracker.common.exception.BusinessException;
import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.openxml4j.exceptions.NotOfficeXmlFileException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 신한카드 이용내역 엑셀(.xlsx) 파서. 행을 읽어 CardStatementRow 로 바꾸기만 하고 DB 는 보지 않는다.
 * 열 순서가 바뀌어도 동작하도록 헤더 이름으로 열을 찾는다. 상태 판정(결제확정·취소·중복 등)은 ExpenseImportService 가 한다.
 */
@Component
public class ShinhanCardStatementParser {

    /** 신한 발급기관 공통코드 (ISSUER 그룹, DefaultCodeInitializer 참조) */
    public static final String ISSUER_CD = "ISSUER_002";

    static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    // 등록 요청 DTO(ImportExpenseRequest)의 최대 행 수도 이 값을 쓴다
    public static final int MAX_ROWS = 2000;
    private static final int HEADER_SCAN_ROWS = 10;
    private static final int MERCHANT_NM_MAX = 200;
    private static final int BIZ_TYPE_NM_MAX = 100;
    // TB_EXPENSE.MEMO 길이, 직접 등록(AddExpenseRequest)의 메모 최대 길이와 같다
    private static final int MEMO_MAX = 500;

    static final String COL_TRADE_DT = "거래일";
    static final String COL_CARD = "이용카드";
    static final String COL_MERCHANT = "가맹점명";
    static final String COL_BIZ_TYPE = "업종";
    static final String COL_APPROVAL_NO = "승인번호";
    static final String COL_AMOUNT = "금액";
    static final String COL_PURCHASE_TYPE = "매입구분";
    static final String COL_USAGE_TYPE = "이용구분";
    static final String COL_CANCEL_STATUS = "취소상태";
    // 카드사 원본에는 없고 사용자가 빈 열(보통 N열)에 직접 추가하는 열 — 지출 메모로 저장한다
    static final String COL_MEMO = "메모";
    // 업종·메모는 비어 있거나 없어도 등록할 수 있어 선택 열이다
    private static final List<String> REQUIRED_COLUMNS = List.of(COL_TRADE_DT, COL_CARD, COL_MERCHANT, COL_APPROVAL_NO,
            COL_AMOUNT, COL_PURCHASE_TYPE, COL_USAGE_TYPE, COL_CANCEL_STATUS);

    // "2026.11.01 16:27" — 시간은 버린다. 엑셀에서 다시 저장해 구분자가 바뀐 경우도 받는다
    private static final Pattern DATE = Pattern.compile("(\\d{4})[.\\-/](\\d{1,2})[.\\-/](\\d{1,2})");
    // "본인562*", "가족123*" → 마지막 숫자 3자리. 본인/가족 접두어는 매칭 키에서 제외한다
    private static final Pattern CARD_MATCH_NO = Pattern.compile("(\\d{3})\\*?\\s*$");
    private static final Pattern APPROVAL_NO = Pattern.compile("^[0-9]{1,20}$");
    // "할부(3개월)", "3개월", "할부 12개월"
    private static final Pattern INSTALLMENT_MONTHS = Pattern.compile("(\\d{1,2})\\s*개월");
    private static final List<String> LUMP_SUM_TYPES = List.of("일시불", "해외일시불");

    private final DataFormatter formatter = new DataFormatter();

    /** 업로드 파일을 열어 데이터 행을 읽는다. 형식이 맞지 않으면 BusinessException */
    public List<CardStatementRow> parse(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("업로드할 파일을 선택해 주세요.");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BusinessException("파일은 5MB 이하만 업로드할 수 있습니다.");
        }
        try (InputStream in = file.getInputStream(); Workbook workbook = new XSSFWorkbook(in)) {
            return parse(workbook);
        } catch (NotOfficeXmlFileException e) {
            // 구형 .xls(OLE2) 나 엑셀이 아닌 파일
            throw new BusinessException("엑셀 2007 이상(.xlsx) 파일만 업로드할 수 있습니다.");
        } catch (POIXMLException | IOException e) {
            throw new BusinessException("엑셀 파일을 읽을 수 없습니다. 카드사에서 받은 원본 파일인지 확인해 주세요.");
        }
    }

    /** 첫 번째 시트에서 헤더를 찾고 그 아래 데이터 행을 읽는다. 거래일이 빈 행(마지막 합계행 등)은 건너뛴다 */
    List<CardStatementRow> parse(Workbook workbook) {
        Sheet sheet = workbook.getSheetAt(0);
        int headerRowIdx = -1;
        Map<String, Integer> columns = Map.of();
        for (int r = sheet.getFirstRowNum(); r <= Math.min(sheet.getLastRowNum(), HEADER_SCAN_ROWS - 1); r++) {
            Map<String, Integer> found = readHeader(sheet.getRow(r));
            if (found.keySet().containsAll(REQUIRED_COLUMNS)) {
                headerRowIdx = r;
                columns = found;
                break;
            }
        }
        if (headerRowIdx < 0) {
            throw new BusinessException("신한카드 이용내역 형식이 아닙니다. 카드사에서 받은 엑셀 파일을 그대로 올려 주세요. (필요한 열: "
                    + String.join(", ", REQUIRED_COLUMNS) + ")");
        }

        List<CardStatementRow> rows = new ArrayList<>();
        for (int r = headerRowIdx + 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null || text(row, columns, COL_TRADE_DT).isEmpty()) continue;
            if (rows.size() >= MAX_ROWS) {
                throw new BusinessException("한 번에 " + MAX_ROWS + "건까지 올릴 수 있습니다. 기간을 나눠 업로드해 주세요.");
            }
            rows.add(readRow(row, columns));
        }
        return rows;
    }

    /** 헤더 이름 → 열 인덱스 */
    private Map<String, Integer> readHeader(Row row) {
        Map<String, Integer> columns = new HashMap<>();
        if (row == null) return columns;
        for (Cell cell : row) {
            String name = formatter.formatCellValue(cell).trim();
            if (!name.isEmpty()) columns.putIfAbsent(name, cell.getColumnIndex());
        }
        return columns;
    }

    /** 데이터 1행을 읽는다. 읽지 못한 필수 값이 있으면 첫 번째 사유를 parseError 에 담는다 */
    private CardStatementRow readRow(Row row, Map<String, Integer> columns) {
        LocalDate expenseDt = readDate(cell(row, columns, COL_TRADE_DT));
        String cardMatchNo = match(CARD_MATCH_NO, text(row, columns, COL_CARD));
        String merchantNm = truncate(text(row, columns, COL_MERCHANT), MERCHANT_NM_MAX);
        String bizTypeNm = truncate(text(row, columns, COL_BIZ_TYPE), BIZ_TYPE_NM_MAX);
        String memo = truncate(text(row, columns, COL_MEMO), MEMO_MAX);
        String approvalNoText = text(row, columns, COL_APPROVAL_NO);
        String approvalNo = APPROVAL_NO.matcher(approvalNoText).matches() ? approvalNoText : null;
        BigDecimal amount = readAmount(cell(row, columns, COL_AMOUNT));
        String usageType = text(row, columns, COL_USAGE_TYPE);

        String parseError = expenseDt == null ? "거래일을 읽지 못했습니다."
                : cardMatchNo == null ? "이용카드의 카드번호 3자리를 읽지 못했습니다."
                : merchantNm == null ? "가맹점명이 없습니다."
                : approvalNo == null ? "승인번호를 읽지 못했습니다."
                : amount == null ? "금액을 읽지 못했습니다."
                : null;

        return new CardStatementRow(row.getRowNum() + 1, expenseDt, cardMatchNo, merchantNm, bizTypeNm, memo, approvalNo, amount,
                text(row, columns, COL_PURCHASE_TYPE), usageType, readInstallmentMonths(usageType),
                text(row, columns, COL_CANCEL_STATUS), parseError);
    }

    /** 이용구분 → 할부 개월 수. 일시불·해외일시불은 1, '할부(3개월)'·'3개월'은 그 숫자, 그 밖에는 null */
    static Integer readInstallmentMonths(String usageType) {
        if (LUMP_SUM_TYPES.contains(usageType)) return 1;
        String months = match(INSTALLMENT_MONTHS, usageType);
        return months == null ? null : Integer.valueOf(months);
    }

    /** 날짜 셀(엑셀에서 다시 저장한 경우) 또는 "yyyy.MM.dd HH:mm" 문자열 → 날짜 */
    private LocalDate readDate(Cell cell) {
        if (cell == null) return null;
        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            return cell.getLocalDateTimeCellValue().toLocalDate();
        }
        Matcher m = DATE.matcher(formatter.formatCellValue(cell));
        if (!m.find()) return null;
        try {
            return LocalDate.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
        } catch (DateTimeException e) {
            return null;
        }
    }

    /** 금액(원 단위). 숫자 셀이면 값 그대로, 문자열이면 콤마를 뺀다. 원 단위가 아니면(소수) null */
    private BigDecimal readAmount(Cell cell) {
        if (cell == null) return null;
        BigDecimal amount;
        try {
            amount = cell.getCellType() == CellType.NUMERIC
                    ? BigDecimal.valueOf(cell.getNumericCellValue())
                    : new BigDecimal(formatter.formatCellValue(cell).replace(",", "").trim());
        } catch (NumberFormatException e) {
            return null;
        }
        amount = amount.stripTrailingZeros();
        return amount.scale() > 0 ? null : amount.setScale(0);
    }

    /** 헤더 이름에 해당하는 셀 (열이 없으면 null) */
    private Cell cell(Row row, Map<String, Integer> columns, String column) {
        Integer idx = columns.get(column);
        return idx == null ? null : row.getCell(idx);
    }

    /** 셀을 화면에 보이는 문자열로 읽는다 (승인번호 앞자리 0 유지). 열이 없거나 비면 "" */
    private String text(Row row, Map<String, Integer> columns, String column) {
        Cell cell = cell(row, columns, column);
        return cell == null ? "" : formatter.formatCellValue(cell).trim();
    }

    /** 정규식의 첫 번째 그룹, 일치하지 않으면 null */
    private static String match(Pattern pattern, String value) {
        Matcher m = pattern.matcher(value);
        return m.find() ? m.group(1) : null;
    }

    /** 빈 값은 null, 최대 길이를 넘으면 자른다 */
    private static String truncate(String value, int max) {
        if (value.isEmpty()) return null;
        return value.length() > max ? value.substring(0, max) : value;
    }
}
