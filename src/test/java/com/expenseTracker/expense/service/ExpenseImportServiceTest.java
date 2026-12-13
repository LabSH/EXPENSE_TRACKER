package com.expenseTracker.expense.service;

import com.expenseTracker.account.entity.Account;
import com.expenseTracker.account.service.AccountService;
import com.expenseTracker.code.entity.Code;
import com.expenseTracker.code.entity.CodeId;
import com.expenseTracker.code.repository.CodeRepository;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.expense.dto.ExpenseImportRowResponse;
import com.expenseTracker.expense.dto.ImportCardMappingRequest;
import com.expenseTracker.expense.dto.ImportExpenseRowRequest;
import com.expenseTracker.expense.entity.Expense;
import com.expenseTracker.expense.parser.CardStatementRow;
import com.expenseTracker.expense.dto.ExpenseImportRowStatus;
import com.expenseTracker.expense.repository.ExpenseRepository;
import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 카드 이용내역 업로드 — 행 상태 판정 우선순위, 중복, 카드 연결 요청 검증, 최종 등록 재검증 */
class ExpenseImportServiceTest {

    private static final String LOGIN_ID = "tester";
    private static final String USER_ID = "user-1";
    private static final String SHINHAN = "ISSUER_002";
    private static final LocalDate DAY = LocalDate.of(2026, 10, 30);

    private ExpenseRepository expenseRepository;
    private final List<Account> accounts = new ArrayList<>();
    private ExpenseImportService service;

    @BeforeEach
    void setUp() {
        AccountService accountService = mock(AccountService.class);
        expenseRepository = mock(ExpenseRepository.class);
        CodeRepository codeRepository = mock(CodeRepository.class);
        UserRepository userRepository = mock(UserRepository.class);

        when(userRepository.findByLoginIdAndDelAt(LOGIN_ID, "N")).thenReturn(Optional.of(User.builder().userId(USER_ID).build()));
        // 실제 AccountService.findCardsByMatchNo 처럼 3자리 → 카드 계좌 (호출 시점의 accounts 기준)
        when(accountService.findCardsByMatchNo(LOGIN_ID, SHINHAN)).thenAnswer(inv -> accounts.stream()
                .collect(Collectors.toMap(Account::getCardMatchNo, a -> a)));
        when(expenseRepository.findByUserIdAndDelAtAndApprovalNoIn(eq(USER_ID), eq("N"), anyCollection())).thenReturn(List.of());
        when(codeRepository.findByIdGroupId(ExpenseService.CATEGORY_GROUP_ID)).thenReturn(List.of(
                Code.builder().id(new CodeId("CATEGORY_007", "CATEGORY")).codeNm("식비").useAt("Y").build(),
                Code.builder().id(new CodeId("CATEGORY_099", "CATEGORY")).codeNm("안씀").useAt("N").build()));

        service = new ExpenseImportService(accountService, expenseRepository, codeRepository, userRepository);
    }

    private void givenCard(long accountId, String matchNo, String useAt) {
        accounts.add(Account.builder().accountId(accountId).userId(USER_ID).accountTypeCd(AccountService.ACCOUNT_TYPE_CARD)
                .accountNm("카드" + accountId).issuerCd(SHINHAN).cardMatchNo(matchNo).useAt(useAt).delAt("N").build());
    }

    private static CardStatementRow row(int rowNo, String matchNo, String approvalNo, String purchase, String usage, Integer months, String cancel) {
        return new CardStatementRow(rowNo, DAY, matchNo, "가게" + rowNo, null, "메모" + rowNo, approvalNo, BigDecimal.valueOf(1000),
                purchase, usage, months, cancel, null);
    }

    private static CardStatementRow confirmed(int rowNo, String matchNo, String approvalNo) {
        return row(rowNo, matchNo, approvalNo, "결제확정", "일시불", 1, "");
    }

    private static CardStatementRow approved(int rowNo, String matchNo, String approvalNo) {
        return row(rowNo, matchNo, approvalNo, "승인", "일시불", 1, "");
    }

    /** 이미 등록된 지출 (상태·금액 지정) */
    private void givenExisting(long expenseId, String approvalNo, String statusCd, long amount) {
        when(expenseRepository.findByUserIdAndDelAtAndApprovalNoIn(eq(USER_ID), eq("N"), anyCollection())).thenReturn(List.of(
                Expense.builder().expenseId(expenseId).accountId(1L).expenseDt(DAY).approvalNo(approvalNo)
                        .amount(BigDecimal.valueOf(amount)).installmentMonths(1).expenseStatusCd(statusCd).build()));
    }

    private List<ExpenseImportRowStatus> statuses(List<CardStatementRow> rows) {
        return service.previewRows(LOGIN_ID, SHINHAN, rows).rows().stream().map(ExpenseImportRowResponse::status).toList();
    }

    @Test
    void 행_상태를_우선순위대로_판정한다() {
        givenCard(1L, "562", "Y");
        CardStatementRow invalid = new CardStatementRow(2, null, "562", "가게", null, null, "1", BigDecimal.ONE, "결제확정", "일시불", 1, "", "거래일을 읽지 못했습니다.");

        List<ExpenseImportRowStatus> result = statuses(List.of(
                invalid,
                row(3, "562", "11", "승인", "일시불", 1, "취소"),        // 취소가 매입구분보다 먼저
                row(4, "562", "12", "승인취소", "일시불", 1, ""),
                row(10, "562", "17", "부분매입", "일시불", 1, ""),       // 승인·결제확정 외 매입구분
                row(5, "562", "13", "결제확정", "할부(7개월)", 7, ""),
                row(6, "562", "14", "결제확정", "할부", null, ""),
                confirmed(7, "562", "15"),
                confirmed(8, "562", "15"),                              // 파일 안 중복
                confirmed(9, "852", "16")));                            // 연결 안 된 카드

        assertThat(result).containsExactly(
                ExpenseImportRowStatus.INVALID, ExpenseImportRowStatus.CANCELED, ExpenseImportRowStatus.CANCELED,
                ExpenseImportRowStatus.UNSUPPORTED, ExpenseImportRowStatus.UNSUPPORTED, ExpenseImportRowStatus.UNSUPPORTED, ExpenseImportRowStatus.READY,
                ExpenseImportRowStatus.DUPLICATE, ExpenseImportRowStatus.NEED_MAPPING);
    }

    @Test
    void 이미_등록된_같은_계좌_거래일_승인번호는_중복이다() {
        givenCard(1L, "562", "Y");
        when(expenseRepository.findByUserIdAndDelAtAndApprovalNoIn(eq(USER_ID), eq("N"), anyCollection())).thenReturn(List.of(
                Expense.builder().accountId(1L).expenseDt(DAY).approvalNo("15").build(),
                Expense.builder().accountId(1L).expenseDt(DAY.minusDays(1)).approvalNo("16").build()));   // 날짜가 다르면 다른 거래

        assertThat(statuses(List.of(confirmed(2, "562", "15"), confirmed(3, "562", "16"))))
                .containsExactly(ExpenseImportRowStatus.DUPLICATE, ExpenseImportRowStatus.READY);
    }

    @Test
    void 미사용_카드에_매칭되면_등록은_가능하고_경고를_붙인다() {
        givenCard(1L, "562", "N");

        ExpenseImportRowResponse r = service.previewRows(LOGIN_ID, SHINHAN, List.of(confirmed(2, "562", "15"))).rows().getFirst();

        assertThat(r.status()).isEqualTo(ExpenseImportRowStatus.READY);
        assertThat(r.unusedAccount()).isTrue();
        assertThat(r.statusMessage()).isEqualTo("미사용 카드의 내역입니다.");
    }

    @Test
    void 이용카드별_매칭_요약을_만든다() {
        givenCard(1L, "562", "Y");

        var cards = service.previewRows(LOGIN_ID, SHINHAN,
                List.of(confirmed(2, "562", "1"), confirmed(3, "562", "2"), confirmed(4, "852", "3"))).cards();

        assertThat(cards).hasSize(2);
        assertThat(cards.get(0).cardMatchNo()).isEqualTo("562");
        assertThat(cards.get(0).rowCount()).isEqualTo(2);
        assertThat(cards.get(0).accountId()).isEqualTo(1L);
        assertThat(cards.get(1).accountId()).isNull();
    }

    @Test
    void 파일에_없거나_이미_연결된_카드번호는_연결할_수_없다() {
        givenCard(1L, "562", "Y");
        List<CardStatementRow> rows = List.of(confirmed(2, "562", "1"), confirmed(3, "852", "2"));

        assertThatThrownBy(() -> service.validateCardMappings(LOGIN_ID, SHINHAN, rows, List.of(new ImportCardMappingRequest("999", 2L, false))))
                .isInstanceOf(BusinessException.class).hasMessageStartingWith("파일에 없는 카드번호(999)");
        assertThatThrownBy(() -> service.validateCardMappings(LOGIN_ID, SHINHAN, rows, List.of(new ImportCardMappingRequest("562", 2L, false))))
                .isInstanceOf(BusinessException.class).hasMessageContaining("이미 '카드1'에 연결");
    }

    @Test
    void 한_카드에_번호_두_개를_연결할_수_없다() {
        List<CardStatementRow> rows = List.of(confirmed(2, "562", "1"), confirmed(3, "852", "2"));

        assertThatThrownBy(() -> service.validateCardMappings(LOGIN_ID, SHINHAN, rows,
                List.of(new ImportCardMappingRequest("562", 2L, false), new ImportCardMappingRequest("852", 2L, false))))
                .isInstanceOf(BusinessException.class)
                .hasMessage("한 카드에 카드번호를 두 개 연결할 수 없습니다.");
    }

    @Test
    void 최종_등록은_서버가_읽은_값과_요청한_카테고리로_만든다() {
        givenCard(1L, "562", "Y");

        var resolved = service.resolveImportRows(LOGIN_ID, SHINHAN, List.of(confirmed(2, "562", "15")),
                List.of(new ImportExpenseRowRequest(2, "15", "CATEGORY_007")));

        assertThat(resolved.skippedDuplicateCount()).isZero();
        var item = resolved.items().getFirst();
        assertThat(item.accountId()).isEqualTo(1L);
        assertThat(item.categoryCd()).isEqualTo("CATEGORY_007");
        assertThat(item.amount()).isEqualByComparingTo(BigDecimal.valueOf(1000));
        assertThat(item.approvalNo()).isEqualTo("15");
        assertThat(item.memo()).isEqualTo("메모2");
    }

    @Test
    void 승인번호가_미리보기와_다르면_다시_업로드하게_한다() {
        givenCard(1L, "562", "Y");

        assertThatThrownBy(() -> service.resolveImportRows(LOGIN_ID, SHINHAN, List.of(confirmed(2, "562", "15")),
                List.of(new ImportExpenseRowRequest(2, "99", "CATEGORY_007"))))
                .isInstanceOf(BusinessException.class)
                .hasMessage("파일 내용이 미리보기와 다릅니다. 다시 업로드해 주세요.");
    }

    @Test
    void 등록할_수_없는_행이나_사용하지_않는_카테고리는_거부한다() {
        givenCard(1L, "562", "Y");
        List<CardStatementRow> rows = List.of(confirmed(2, "562", "15"), row(3, "562", "16", "승인취소", "일시불", 1, ""));

        assertThatThrownBy(() -> service.resolveImportRows(LOGIN_ID, SHINHAN, rows, List.of(new ImportExpenseRowRequest(3, "16", "CATEGORY_007"))))
                .isInstanceOf(BusinessException.class).hasMessageStartingWith("3행은 등록할 수 없습니다.");
        assertThatThrownBy(() -> service.resolveImportRows(LOGIN_ID, SHINHAN, rows, List.of(new ImportExpenseRowRequest(2, "15", "CATEGORY_099"))))
                .isInstanceOf(BusinessException.class).hasMessage("2행의 카테고리가 올바르지 않습니다.");
    }

    @Test
    void 그_사이_이미_등록된_건은_오류_없이_건너뛴다() {
        givenCard(1L, "562", "Y");
        when(expenseRepository.findByUserIdAndDelAtAndApprovalNoIn(eq(USER_ID), eq("N"), any()))
                .thenReturn(List.of(Expense.builder().accountId(1L).expenseDt(DAY).approvalNo("15").build()));

        var resolved = service.resolveImportRows(LOGIN_ID, SHINHAN, List.of(confirmed(2, "562", "15")),
                List.of(new ImportExpenseRowRequest(2, "15", "CATEGORY_007")));

        assertThat(resolved.items()).isEmpty();
        assertThat(resolved.skippedDuplicateCount()).isEqualTo(1);
    }
    @Test
    void 승인_행은_등록_가능하고_승인_상태로_만든다() {
        givenCard(1L, "562", "Y");

        ExpenseImportRowResponse r = service.previewRows(LOGIN_ID, SHINHAN, List.of(approved(2, "562", "15"))).rows().getFirst();
        var resolved = service.resolveImportRows(LOGIN_ID, SHINHAN, List.of(approved(2, "562", "15"), confirmed(3, "562", "16")),
                List.of(new ImportExpenseRowRequest(2, "15", "CATEGORY_007"), new ImportExpenseRowRequest(3, "16", "CATEGORY_007")));

        assertThat(r.status()).isEqualTo(ExpenseImportRowStatus.READY);
        assertThat(r.approval()).isTrue();
        assertThat(resolved.items()).extracting(i -> i.expenseStatusCd())
                .containsExactly(ExpenseService.EXPENSE_STATUS_APPROVED, ExpenseService.EXPENSE_STATUS_CONFIRMED);
    }

    @Test
    void 승인으로_등록된_건이_결제확정으로_나오면_확정_전환이고_금액이_다르면_알린다() {
        givenCard(1L, "562", "Y");
        givenExisting(77L, "15", ExpenseService.EXPENSE_STATUS_APPROVED, 900);

        ExpenseImportRowResponse r = service.previewRows(LOGIN_ID, SHINHAN, List.of(confirmed(2, "562", "15"))).rows().getFirst();

        assertThat(r.status()).isEqualTo(ExpenseImportRowStatus.CONFIRM);
        assertThat(r.statusMessage()).contains("금액 900원 → 1,000원");
    }

    @Test
    void 확정_전환은_카테고리_없이_전환_목록에_담는다() {
        givenCard(1L, "562", "Y");
        givenExisting(77L, "15", ExpenseService.EXPENSE_STATUS_APPROVED, 1000);

        var resolved = service.resolveImportRows(LOGIN_ID, SHINHAN, List.of(confirmed(2, "562", "15")),
                List.of(new ImportExpenseRowRequest(2, "15", null)));

        assertThat(resolved.items()).isEmpty();
        assertThat(resolved.confirms()).hasSize(1);
        assertThat(resolved.confirms().getFirst().expenseId()).isEqualTo(77L);
        assertThat(resolved.confirms().getFirst().amount()).isEqualByComparingTo(BigDecimal.valueOf(1000));
    }

    @Test
    void 승인_건을_다시_올리거나_확정_건이_다시_나오면_중복이다() {
        givenCard(1L, "562", "Y");
        givenExisting(77L, "15", ExpenseService.EXPENSE_STATUS_APPROVED, 1000);
        assertThat(statuses(List.of(approved(2, "562", "15")))).containsExactly(ExpenseImportRowStatus.DUPLICATE);

        givenExisting(78L, "15", ExpenseService.EXPENSE_STATUS_CONFIRMED, 1000);
        assertThat(statuses(List.of(confirmed(2, "562", "15"), approved(3, "562", "15"))))
                .containsExactly(ExpenseImportRowStatus.DUPLICATE, ExpenseImportRowStatus.DUPLICATE);
    }
    @Test
    void 연결된_카드의_주_사용_카테고리를_카드_요약에_싣는다() {
        accounts.add(Account.builder().accountId(1L).userId(USER_ID).accountTypeCd(AccountService.ACCOUNT_TYPE_CARD)
                .accountNm("교통카드").issuerCd(SHINHAN).cardMatchNo("562").defaultCategoryCd("CATEGORY_007").useAt("Y").delAt("N").build());

        var cards = service.previewRows(LOGIN_ID, SHINHAN, List.of(confirmed(2, "562", "1"), confirmed(3, "852", "2"))).cards();

        assertThat(cards).extracting(c -> c.defaultCategoryCd()).containsExactly("CATEGORY_007", null);
    }
}
