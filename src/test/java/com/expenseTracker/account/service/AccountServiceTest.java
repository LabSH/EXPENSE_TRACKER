package com.expenseTracker.account.service;

import com.expenseTracker.account.dto.AccountResponse;
import com.expenseTracker.account.entity.Account;
import com.expenseTracker.account.repository.AccountRepository;
import com.expenseTracker.code.entity.CodeId;
import com.expenseTracker.code.repository.CodeRepository;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 계좌 등록·수정 — 발급기관 코드 검증과 카드식별번호(사용자+발급기관+3자리) 중복 방지 */
class AccountServiceTest {

    private static final String USER_ID = "user-1";
    private static final String SHINHAN = "ISSUER_002";

    private AccountRepository accountRepository;
    private CodeRepository codeRepository;
    private AccountService service;

    @BeforeEach
    void setUp() {
        accountRepository = mock(AccountRepository.class);
        codeRepository = mock(CodeRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        service = new AccountService(accountRepository, codeRepository, userRepository);

        when(userRepository.findByLoginIdAndDelAt("tester", "N"))
                .thenReturn(Optional.of(User.builder().userId(USER_ID).build()));
        when(codeRepository.existsById(new CodeId(SHINHAN, "ISSUER"))).thenReturn(true);
    }

    private Account card(Long id, String name, String useAt) {
        return Account.builder().accountId(id).userId(USER_ID).accountTypeCd(AccountService.ACCOUNT_TYPE_CARD)
                .accountNm(name).issuerCd(SHINHAN).cardMatchNo("562").useAt(useAt).delAt("N").build();
    }

    @Test
    void 카드에_발급기관과_3자리를_넣으면_저장한다() {
        AccountResponse res = service.addAccount("tester", AccountService.ACCOUNT_TYPE_CARD, "신용카드", SHINHAN, "562", null, null);

        assertThat(res.issuerCd()).isEqualTo(SHINHAN);
        assertThat(res.cardMatchNo()).isEqualTo("562");
    }

    @Test
    void 카드가_아니면_3자리는_조용히_비운다() {
        AccountResponse res = service.addAccount("tester", AccountService.ACCOUNT_TYPE_BANK, "월급통장", SHINHAN, "562", null, null);

        assertThat(res.cardMatchNo()).isNull();
    }

    @Test
    void 카드번호_3자리를_넣고_발급기관이_없으면_막는다() {
        assertThatThrownBy(() -> service.addAccount("tester", AccountService.ACCOUNT_TYPE_CARD, "신용카드", "", "562", null, null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("카드번호 3자리를 입력하면 발급기관을 선택해야 합니다.");
        verify(accountRepository, never()).save(any());
    }

    @Test
    void 없는_발급기관_코드면_막는다() {
        assertThatThrownBy(() -> service.addAccount("tester", AccountService.ACCOUNT_TYPE_CARD, "신용카드", "ISSUER_999", null, null, null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("발급기관이 올바르지 않습니다.");
    }

    @Test
    void 같은_발급기관에_같은_3자리_카드가_있으면_등록을_막는다() {
        when(accountRepository.findByUserIdAndIssuerCdAndCardMatchNoAndDelAt(USER_ID, SHINHAN, "562", "N"))
                .thenReturn(Optional.of(card(1L, "기존카드", "Y")));

        assertThatThrownBy(() -> service.addAccount("tester", AccountService.ACCOUNT_TYPE_CARD, "새카드", SHINHAN, "562", null, null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("같은 발급기관에 같은 번호의 카드 '기존카드'이(가) 이미 있습니다.");
        verify(accountRepository, never()).save(any());
    }

    @Test
    void 미사용_카드와_겹쳐도_막고_미사용임을_알려준다() {
        when(accountRepository.findByUserIdAndIssuerCdAndCardMatchNoAndDelAt(USER_ID, SHINHAN, "562", "N"))
                .thenReturn(Optional.of(card(1L, "만료카드", "N")));

        assertThatThrownBy(() -> service.addAccount("tester", AccountService.ACCOUNT_TYPE_CARD, "새카드", SHINHAN, "562", null, null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("같은 발급기관에 같은 번호의 카드 '만료카드'이(가) 이미 있습니다. (미사용 카드 포함)");
    }

    @Test
    void 자기_자신을_그대로_수정하면_중복으로_보지_않는다() {
        Account self = card(1L, "신용카드", "Y");
        when(accountRepository.findById(1L)).thenReturn(Optional.of(self));
        when(accountRepository.findByUserIdAndIssuerCdAndCardMatchNoAndDelAt(USER_ID, SHINHAN, "562", "N"))
                .thenReturn(Optional.of(self));

        AccountResponse res = service.updateAccount("tester", 1L, AccountService.ACCOUNT_TYPE_CARD, "신용카드(이름변경)", SHINHAN, "562", null, null);

        assertThat(res.accountNm()).isEqualTo("신용카드(이름변경)");
    }

    @Test
    void 업로드에서_처음_보는_카드번호를_카드에_연결한다() {
        Account target = Account.builder().accountId(2L).userId(USER_ID).accountTypeCd(AccountService.ACCOUNT_TYPE_CARD)
                .accountNm("체크카드").useAt("Y").delAt("N").build();
        when(accountRepository.findById(2L)).thenReturn(Optional.of(target));

        service.assignCardMatchNo("tester", 2L, SHINHAN, "852", false);

        assertThat(target.getIssuerCd()).isEqualTo(SHINHAN);
        assertThat(target.getCardMatchNo()).isEqualTo("852");
    }

    @Test
    void 이미_다른_번호가_있으면_덮어쓰기를_확인해야_바꾼다() {
        Account target = card(1L, "신용카드", "Y");
        when(accountRepository.findById(1L)).thenReturn(Optional.of(target));

        assertThatThrownBy(() -> service.assignCardMatchNo("tester", 1L, SHINHAN, "999", false))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("이미 다른 발급기관·카드번호가 등록되어 있습니다");

        service.assignCardMatchNo("tester", 1L, SHINHAN, "999", true);
        assertThat(target.getCardMatchNo()).isEqualTo("999");
    }

    @Test
    void 미사용_카드나_카드가_아닌_계좌에는_연결할_수_없다() {
        when(accountRepository.findById(1L)).thenReturn(Optional.of(card(1L, "만료카드", "N")));
        when(accountRepository.findById(3L)).thenReturn(Optional.of(Account.builder().accountId(3L).userId(USER_ID)
                .accountTypeCd(AccountService.ACCOUNT_TYPE_BANK).accountNm("통장").useAt("Y").delAt("N").build()));

        assertThatThrownBy(() -> service.assignCardMatchNo("tester", 1L, SHINHAN, "852", false))
                .isInstanceOf(BusinessException.class).hasMessage("사용하지 않는 카드는 연결할 수 없습니다.");
        assertThatThrownBy(() -> service.assignCardMatchNo("tester", 3L, SHINHAN, "852", false))
                .isInstanceOf(BusinessException.class).hasMessage("카드 유형의 계좌만 연결할 수 있습니다.");
    }

    @Test
    void 카드를_계좌로_바꾸면_3자리를_비운다() {
        Account self = card(1L, "신용카드", "Y");
        when(accountRepository.findById(1L)).thenReturn(Optional.of(self));

        service.updateAccount("tester", 1L, AccountService.ACCOUNT_TYPE_BANK, "통장", SHINHAN, "562", null, null);

        assertThat(self.getCardMatchNo()).isNull();
    }
    @Test
    void 카드는_주_사용_카테고리를_저장하고_카드가_아니면_비운다() {
        when(codeRepository.existsById(new CodeId("CATEGORY_007", "CATEGORY"))).thenReturn(true);

        AccountResponse cardRes = service.addAccount("tester", AccountService.ACCOUNT_TYPE_CARD, "교통카드", SHINHAN, "562", "CATEGORY_007", null);
        AccountResponse bankRes = service.addAccount("tester", AccountService.ACCOUNT_TYPE_BANK, "통장", SHINHAN, null, "CATEGORY_007", null);

        assertThat(cardRes.defaultCategoryCd()).isEqualTo("CATEGORY_007");
        assertThat(bankRes.defaultCategoryCd()).isNull();
    }

    @Test
    void 없는_주_사용_카테고리는_거부한다() {
        assertThatThrownBy(() -> service.addAccount("tester", AccountService.ACCOUNT_TYPE_CARD, "카드", SHINHAN, "562", "CATEGORY_999", null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("주 사용 카테고리가 올바르지 않습니다.");
    }
}
