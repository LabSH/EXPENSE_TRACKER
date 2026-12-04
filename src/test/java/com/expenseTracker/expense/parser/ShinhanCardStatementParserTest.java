package com.expenseTracker.expense.parser;

import com.expenseTracker.common.exception.BusinessException;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 신한카드 이용내역 엑셀 파싱 — 헤더 이름으로 열을 찾고, 합계행은 건너뛰고, 승인번호 앞자리 0 을 지킨다 */
class ShinhanCardStatementParserTest {

    private static final String[] HEADER = {"거래일", "카드구분", "이용카드", "가맹점명", "업종", "승인번호", "금액",
            "매입구분", "이용구분", "거래통화", "최초결제일자", "해외이용금액", "취소상태"};

    private final ShinhanCardStatementParser parser = new ShinhanCardStatementParser();

    /** 헤더 + 데이터 행으로 워크북을 만든다. 금액(7번째 열)은 실제 파일처럼 숫자 셀로 넣는다 */
    private static Workbook workbook(String[] header, Object[]... rows) {
        Workbook wb = new XSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row h = sheet.createRow(0);
        for (int i = 0; i < header.length; i++) h.createCell(i).setCellValue(header[i]);
        for (int r = 0; r < rows.length; r++) {
            Row row = sheet.createRow(r + 1);
            for (int c = 0; c < rows[r].length; c++) {
                Object v = rows[r][c];
                if (v instanceof Number n) row.createCell(c).setCellValue(n.doubleValue());
                else if (v != null) row.createCell(c).setCellValue(v.toString());
            }
        }
        return wb;
    }

    private static Object[] row(String dt, String card, String merchant, String approvalNo, double amount, String purchase, String usage) {
        return new Object[]{dt, "신용", card, merchant, "", approvalNo, amount, purchase, usage, "", "", "", ""};
    }

    @Test
    void 결제확정_행을_읽고_시간은_버리고_승인번호_앞자리_0을_지킨다() {
        List<CardStatementRow> rows = parser.parse(workbook(HEADER,
                row("2026.10.30 20:30", "본인562*", "(주)이마트  은평점", "09150412", 56900.0, "결제확정", "일시불")));

        CardStatementRow r = rows.getFirst();
        assertThat(r.rowNo()).isEqualTo(2);
        assertThat(r.expenseDt()).isEqualTo(LocalDate.of(2026, 10, 30));
        assertThat(r.cardMatchNo()).isEqualTo("562");
        assertThat(r.merchantNm()).isEqualTo("(주)이마트  은평점");
        assertThat(r.bizTypeNm()).isNull();
        assertThat(r.approvalNo()).isEqualTo("09150412");
        assertThat(r.amount()).isEqualByComparingTo(BigDecimal.valueOf(56900));
        assertThat(r.purchaseType()).isEqualTo("결제확정");
        assertThat(r.installmentMonths()).isEqualTo(1);
        assertThat(r.parseError()).isNull();
        assertThat(r.memo()).isNull();   // 원본 양식에는 메모 열이 없다
    }

    @Test
    void 사용자가_추가한_메모_열을_읽고_빈_값은_null_로_둔다() {
        String[] header = Arrays.copyOf(HEADER, HEADER.length + 1);
        header[HEADER.length] = "메모";   // N열
        Object[] withMemo = Arrays.copyOf(row("2026.11.01", "본인562*", "가게", "1", 1000.0, "결제확정", "일시불"), header.length);
        withMemo[HEADER.length] = "  회식 1차  ";
        Object[] blankMemo = Arrays.copyOf(row("2026.11.01", "본인562*", "가게", "2", 1000.0, "결제확정", "일시불"), header.length);

        List<CardStatementRow> rows = parser.parse(workbook(header, withMemo, blankMemo));

        assertThat(rows).extracting(CardStatementRow::memo).containsExactly("회식 1차", null);
    }

    @Test
    void 메모가_500자를_넘으면_자른다() {
        String[] header = {"거래일", "이용카드", "가맹점명", "승인번호", "금액", "매입구분", "이용구분", "취소상태", "메모"};
        List<CardStatementRow> rows = parser.parse(workbook(header,
                new Object[]{"2026.11.01", "본인562*", "가게", "1", 1000.0, "결제확정", "일시불", "", "가".repeat(501)}));

        assertThat(rows.getFirst().memo()).hasSize(500);
    }

    @Test
    void 합계행처럼_거래일이_빈_행은_건너뛴다() {
        Object[] total = {"", "", "", "총 2건", "", "", 3800.0, "", "", "", "", "", ""};
        List<CardStatementRow> rows = parser.parse(workbook(HEADER,
                row("2026.11.01 16:27", "본인562*", "가게", "32111081", 1900.0, "승인", "일시불"),
                row("2026.11.01 15:51", "본인852*", "GS25", "31668411", 1900.0, "결제확정", "일시불"),
                total));

        assertThat(rows).hasSize(2);
    }

    @Test
    void 열_순서가_바뀌고_업종_열이_없어도_헤더_이름으로_읽는다() {
        String[] header = {"승인번호", "금액", "가맹점명", "이용카드", "거래일", "매입구분", "이용구분", "취소상태"};
        List<CardStatementRow> rows = parser.parse(workbook(header,
                new Object[]{"354290", 13486.0, "BLIZZARD", "가족123*", "2026.10.31 20:06", "결제확정", "해외일시불", ""}));

        CardStatementRow r = rows.getFirst();
        assertThat(r.cardMatchNo()).isEqualTo("123");
        assertThat(r.approvalNo()).isEqualTo("354290");
        assertThat(r.installmentMonths()).isEqualTo(1);
        assertThat(r.bizTypeNm()).isNull();
    }

    @Test
    void 필수_헤더가_없으면_형식_오류() {
        String[] header = {"거래일", "가맹점명", "금액"};

        assertThatThrownBy(() -> parser.parse(workbook(header)))
                .isInstanceOf(BusinessException.class)
                .hasMessageStartingWith("신한카드 이용내역 형식이 아닙니다.");
    }

    @Test
    void 이용구분에서_할부_개월을_읽는다() {
        assertThat(ShinhanCardStatementParser.readInstallmentMonths("일시불")).isEqualTo(1);
        assertThat(ShinhanCardStatementParser.readInstallmentMonths("해외일시불")).isEqualTo(1);
        assertThat(ShinhanCardStatementParser.readInstallmentMonths("할부(3개월)")).isEqualTo(3);
        assertThat(ShinhanCardStatementParser.readInstallmentMonths("3개월")).isEqualTo(3);
        assertThat(ShinhanCardStatementParser.readInstallmentMonths("할부 12개월")).isEqualTo(12);
        assertThat(ShinhanCardStatementParser.readInstallmentMonths("할부")).isNull();
        assertThat(ShinhanCardStatementParser.readInstallmentMonths("리볼빙")).isNull();
    }

    @Test
    void 읽지_못한_값은_행_오류로_남긴다() {
        List<CardStatementRow> rows = parser.parse(workbook(HEADER,
                row("2026.11.01", "본인*", "가게", "32111081", 1900.0, "결제확정", "일시불"),
                row("2026.11.01", "본인562*", "가게", "A123", 1900.0, "결제확정", "일시불"),
                row("2026.11.01", "본인562*", "가게", "32111082", 1900.5, "결제확정", "일시불")));

        assertThat(rows).extracting(CardStatementRow::parseError).containsExactly(
                "이용카드의 카드번호 3자리를 읽지 못했습니다.", "승인번호를 읽지 못했습니다.", "금액을 읽지 못했습니다.");
    }

    @Test
    void 행이_너무_많으면_나눠_올리도록_안내한다() {
        Object[][] rows = new Object[ShinhanCardStatementParser.MAX_ROWS + 1][];
        for (int i = 0; i < rows.length; i++) rows[i] = row("2026.11.01", "본인562*", "가게", String.valueOf(i + 1), 1000.0, "결제확정", "일시불");

        assertThatThrownBy(() -> parser.parse(workbook(HEADER, rows)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("기간을 나눠 업로드");
    }

    @Test
    void 업로드_파일이_xlsx가_아니면_거부한다() {
        MockMultipartFile xls = new MockMultipartFile("file", "a.xls", "application/vnd.ms-excel", "not an excel file".getBytes());

        assertThatThrownBy(() -> parser.parse(xls))
                .isInstanceOf(BusinessException.class)
                .hasMessage("엑셀 2007 이상(.xlsx) 파일만 업로드할 수 있습니다.");
    }

    @Test
    void 업로드_파일을_열어_읽는다() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (Workbook wb = workbook(HEADER, row("2026.11.01 16:27", "본인562*", "가게", "32111081", 1900.0, "결제확정", "일시불"))) {
            wb.write(out);
        }

        List<CardStatementRow> rows = parser.parse(new MockMultipartFile("file", "a.xlsx", null, out.toByteArray()));

        assertThat(rows).singleElement().extracting(CardStatementRow::approvalNo).isEqualTo("32111081");
    }
}
