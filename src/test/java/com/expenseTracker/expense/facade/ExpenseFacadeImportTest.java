package com.expenseTracker.expense.facade;

import com.expenseTracker.account.service.AccountService;
import com.expenseTracker.attachfile.service.AttachFileService;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.expense.dto.ImportExpenseRequest;
import com.expenseTracker.expense.dto.ImportExpenseRowRequest;
import com.expenseTracker.expense.parser.CardStatementParser;
import com.expenseTracker.expense.parser.CardStatementRow;
import com.expenseTracker.expense.service.ExpenseImportService;
import com.expenseTracker.expense.service.ExpenseService;
import com.expenseTracker.fixedexpense.service.FixedExpenseService;
import com.expenseTracker.income.service.IncomeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 카드 이용내역 업로드 — 고른 카드사의 파서로 읽고, 지원하지 않는 카드사는 거부한다 */
class ExpenseFacadeImportTest {

    private static final MultipartFile FILE = new MockMultipartFile("file", "a.xlsx", null, new byte[]{1});

    private ExpenseImportService expenseImportService;
    private CardStatementParser shinhan;
    private CardStatementParser kb;
    private ExpenseFacade facade;

    @BeforeEach
    void setUp() {
        expenseImportService = mock(ExpenseImportService.class);
        shinhan = parser("ISSUER_002");
        kb = parser("ISSUER_001");
        when(expenseImportService.previewRows(any(), any(), any())).thenReturn(new ExpenseImportService.Preview(List.of(), List.of()));

        facade = new ExpenseFacade(mock(ExpenseService.class), mock(AccountService.class), mock(FixedExpenseService.class),
                mock(IncomeService.class), mock(AttachFileService.class), expenseImportService, List.of(shinhan, kb));
    }

    private static CardStatementParser parser(String issuerCd) {
        CardStatementParser p = mock(CardStatementParser.class);
        when(p.issuerCd()).thenReturn(issuerCd);
        when(p.parse(any())).thenReturn(List.<CardStatementRow>of());
        return p;
    }

    @Test
    void 등록된_파서의_카드사만_업로드_목록에_나온다() {
        assertThat(facade.findImportIssuerCds()).containsExactly("ISSUER_001", "ISSUER_002");
    }

    @Test
    void 고른_카드사의_파서로_파일을_읽는다() {
        facade.previewImport("tester", "ISSUER_002", FILE);

        verify(shinhan).parse(FILE);
        verify(kb, never()).parse(any());
        verify(expenseImportService).previewRows("tester", "ISSUER_002", List.of());
    }

    @Test
    void 지원하지_않는_카드사는_미리보기와_등록_모두_거부한다() {
        ImportExpenseRequest req = new ImportExpenseRequest(List.of(new ImportExpenseRowRequest(2, "1", "CATEGORY_007")), null);

        assertThatThrownBy(() -> facade.previewImport("tester", "ISSUER_999", FILE))
                .isInstanceOf(BusinessException.class).hasMessage("이용내역 업로드를 지원하지 않는 카드사입니다.");
        assertThatThrownBy(() -> facade.addImportedExpenses("tester", "ISSUER_999", FILE, req))
                .isInstanceOf(BusinessException.class).hasMessage("이용내역 업로드를 지원하지 않는 카드사입니다.");
        verify(shinhan, never()).parse(any());
    }
}
