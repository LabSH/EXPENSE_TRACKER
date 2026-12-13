package com.expenseTracker.account.service;

import com.expenseTracker.account.dto.AccountResponse;
import com.expenseTracker.account.entity.Account;
import com.expenseTracker.account.repository.AccountRepository;
import com.expenseTracker.code.dto.CodeResponse;
import com.expenseTracker.code.entity.Code;
import com.expenseTracker.code.entity.CodeId;
import com.expenseTracker.code.repository.CodeRepository;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AccountService {

    private static final String ACCOUNT_TYPE_GROUP_ID = "ACCOUNTTYPE";
    // 발급기관 공통코드 그룹 (DATABASE/DML/TB_CO_CODE_ISSUER.sql 참조)
    private static final String ISSUER_GROUP_ID = "ISSUER";
    private static final String CATEGORY_GROUP_ID = "CATEGORY";
    // ACCOUNTTYPE 공통코드 중 '계좌' (DATABASE/DML/TB_CO_CODE_ACCOUNTTYPE.sql 참조)
    public static final String ACCOUNT_TYPE_BANK = "ACCOUNTTYPE_002";
    // ACCOUNTTYPE 공통코드 중 '카드' — 할부는 카드 결제일 때만 허용
    public static final String ACCOUNT_TYPE_CARD = "ACCOUNTTYPE_001";
    // 사용여부 '사용' (USE_AT)
    public static final String USE_Y = "Y";

    private final AccountRepository accountRepository;
    private final CodeRepository codeRepository;
    private final UserRepository userRepository;

    /** 로그인한 사용자의 계좌·카드 목록 조회 */
    @Transactional(readOnly = true)
    public List<AccountResponse> findMyAccounts(String loginId) {
        User user = findActiveUser(loginId);
        return toResponses(accountRepository.findByUserIdAndDelAtOrderByUseAtDescRgsDtDesc(user.getUserId(), "N"));
    }

    /**
     * 새 내역 입력 모달용 드롭다운 옵션 — 사용 중인 계좌만.
     * codeId = 계좌ID 문자열, codeNm = "생활비 카드 (국민)" 형태의 표시 라벨.
     */
    @Transactional(readOnly = true)
    public List<CodeResponse> findMyAccountOptions(String loginId) {
        return toOptions(findMyAccounts(loginId), null, true);
    }

    /** 지정한 계좌유형의 사용 중인 계좌만 입력용 옵션으로 변환 (예: 입금계좌는 '계좌' 유형만) */
    @Transactional(readOnly = true)
    public List<CodeResponse> findMyAccountOptions(String loginId, String accountTypeCd) {
        return toOptions(findMyAccounts(loginId), accountTypeCd, true);
    }

    /** 목록 필터용 옵션 — 과거 내역도 찾을 수 있도록 미사용 계좌까지 포함하고 라벨에 표시한다 */
    @Transactional(readOnly = true)
    public List<CodeResponse> findMyAccountFilterOptions(String loginId) {
        return toOptions(findMyAccounts(loginId), null, false);
    }

    /** 지정한 계좌유형의 필터용 옵션 (미사용 포함) */
    @Transactional(readOnly = true)
    public List<CodeResponse> findMyAccountFilterOptions(String loginId, String accountTypeCd) {
        return toOptions(findMyAccounts(loginId), accountTypeCd, false);
    }

    /** 계좌 목록을 드롭다운 옵션으로 변환. accountTypeCd 가 null 이면 유형 무관, activeOnly 면 사용 중만 */
    private List<CodeResponse> toOptions(List<AccountResponse> accounts, String accountTypeCd, boolean activeOnly) {
        return accounts.stream()
                .filter(a -> accountTypeCd == null || accountTypeCd.equals(a.accountTypeCd()))
                .filter(a -> !activeOnly || USE_Y.equals(a.useAt()))
                .map(a -> new CodeResponse(String.valueOf(a.accountId()), "ACCOUNT", buildOptionLabel(a), 0, "Y"))
                .toList();
    }

    /** "생활비 카드 (국민)" — 발급기관이 있으면 괄호로 덧붙이고, 미사용이면 " (미사용)"을 붙인다 */
    private String buildOptionLabel(AccountResponse a) {
        String label = a.issuerNm() != null ? a.accountNm() + " (" + a.issuerNm() + ")" : a.accountNm();
        return USE_Y.equals(a.useAt()) ? label : label + " (미사용)";
    }

    /** 계좌·카드 등록 */
    @Transactional
    public AccountResponse addAccount(String loginId, String accountTypeCd, String accountNm, String issuerCd, String cardMatchNo,
                                      String defaultCategoryCd, String memo) {
        User user = findActiveUser(loginId);
        String issuer = blankToNull(issuerCd);
        String matchNo = normalizeCardMatchNo(accountTypeCd, cardMatchNo);
        validateIssuerAndCardMatchNo(user.getUserId(), null, issuer, matchNo);
        String defaultCategory = normalizeDefaultCategoryCd(accountTypeCd, defaultCategoryCd);

        Account account = Account.builder()
                .userId(user.getUserId())
                .accountTypeCd(accountTypeCd)
                .accountNm(accountNm)
                .issuerCd(issuer)
                .cardMatchNo(matchNo)
                .defaultCategoryCd(defaultCategory)
                .memo(blankToNull(memo))
                .useAt("Y")
                .delAt("N")
                .rgsUserId(loginId)
                .build();
        accountRepository.save(account);

        return toResponses(List.of(account)).getFirst();
    }

    /** 계좌·카드 수정. 본인 소유이면서 삭제되지 않은 건만 수정 가능 */
    @Transactional
    public AccountResponse updateAccount(String loginId, Long accountId, String accountTypeCd, String accountNm, String issuerCd, String cardMatchNo,
                                         String defaultCategoryCd, String memo) {
        User user = findActiveUser(loginId);
        Account account = findOwnedAccount(user.getUserId(), accountId);
        String issuer = blankToNull(issuerCd);
        String matchNo = normalizeCardMatchNo(accountTypeCd, cardMatchNo);
        validateIssuerAndCardMatchNo(user.getUserId(), accountId, issuer, matchNo);
        String defaultCategory = normalizeDefaultCategoryCd(accountTypeCd, defaultCategoryCd);

        account.setAccountTypeCd(accountTypeCd);
        account.setAccountNm(accountNm);
        account.setIssuerCd(issuer);
        account.setCardMatchNo(matchNo);
        account.setDefaultCategoryCd(defaultCategory);
        account.setMemo(blankToNull(memo));
        account.setUpdUserId(loginId);

        return toResponses(List.of(account)).getFirst();
    }

    /** 계좌·카드 논리 삭제. 본인 소유이면서 삭제되지 않은 건만 삭제 가능 */
    @Transactional
    public void deleteAccount(String loginId, Long accountId) {
        User user = findActiveUser(loginId);
        Account account = findOwnedAccount(user.getUserId(), accountId);

        account.setDelAt("Y");
        account.setUpdUserId(loginId);
    }

    /** 계좌·카드 사용여부 전환 (Y=사용, N=미사용). 진행 중 고정지출 확인은 Facade 가 먼저 한다 */
    @Transactional
    public AccountResponse changeUseAt(String loginId, Long accountId, String useAt) {
        User user = findActiveUser(loginId);
        Account account = findOwnedAccount(user.getUserId(), accountId);

        account.setUseAt(useAt);
        account.setUpdUserId(loginId);

        return toResponses(List.of(account)).getFirst();
    }

    /**
     * 카드 이용내역 업로드에서 처음 보는 이용카드(3자리)를 내 카드 계좌에 연결한다. 다음 업로드부터 자동 매칭된다.
     * 새로 고르는 것이라 사용 중인 카드만 허용한다(계좌 사용여부 규칙). 이미 다른 발급기관·번호가 있으면(재발급 등)
     * 사용자가 덮어쓰기를 확인한 경우(replaceExisting)에만 바꾼다.
     */
    @Transactional
    public void assignCardMatchNo(String loginId, Long accountId, String issuerCd, String cardMatchNo, boolean replaceExisting) {
        User user = findActiveUser(loginId);
        Account account = findOwnedAccount(user.getUserId(), accountId);
        if (!ACCOUNT_TYPE_CARD.equals(account.getAccountTypeCd())) {
            throw new BusinessException("카드 유형의 계좌만 연결할 수 있습니다.");
        }
        if (!USE_Y.equals(account.getUseAt())) {
            throw new BusinessException("사용하지 않는 카드는 연결할 수 없습니다.");
        }
        boolean changesNo = account.getCardMatchNo() != null && !account.getCardMatchNo().equals(cardMatchNo);
        boolean changesIssuer = account.getIssuerCd() != null && !account.getIssuerCd().equals(issuerCd);
        if ((changesNo || changesIssuer) && !replaceExisting) {
            throw new BusinessException("'" + account.getAccountNm() + "' 카드에 이미 다른 발급기관·카드번호가 등록되어 있습니다. 바꾸려면 다시 확인해 주세요.");
        }
        validateIssuerAndCardMatchNo(user.getUserId(), accountId, issuerCd, cardMatchNo);

        account.setIssuerCd(issuerCd);
        account.setCardMatchNo(cardMatchNo);
        account.setUpdUserId(loginId);
    }

    /**
     * 발급기관 + 카드식별번호(3자리)가 등록된 카드 계좌를 3자리 기준으로 조회 — 카드 이용내역 업로드 매칭용.
     * 과거 내역은 미사용 카드에 걸릴 수 있어 미사용 카드도 포함한다(삭제 제외). 번호는 부분 UNIQUE 라 3자리당 1건이다.
     */
    @Transactional(readOnly = true)
    public Map<String, Account> findCardsByMatchNo(String loginId, String issuerCd) {
        User user = findActiveUser(loginId);
        return accountRepository.findByUserIdAndDelAtOrderByUseAtDescRgsDtDesc(user.getUserId(), "N").stream()
                .filter(a -> ACCOUNT_TYPE_CARD.equals(a.getAccountTypeCd()))
                .filter(a -> issuerCd.equals(a.getIssuerCd()) && a.getCardMatchNo() != null)
                .collect(Collectors.toMap(Account::getCardMatchNo, a -> a, (first, second) -> first));
    }

    /** 로그인한 사용자 본인의 삭제되지 않은 계좌인지 확인, 아니면 예외 발생 */
    @Transactional(readOnly = true)
    public void validateOwnedAccount(String loginId, Long accountId) {
        findOwnedAccount(findActiveUser(loginId).getUserId(), accountId);
    }

    /** 카드식별번호는 카드 유형에만 둔다. 카드가 아니면(수정으로 카드 → 계좌 전환 포함) 조용히 비운다 */
    private String normalizeCardMatchNo(String accountTypeCd, String cardMatchNo) {
        return ACCOUNT_TYPE_CARD.equals(accountTypeCd) ? blankToNull(cardMatchNo) : null;
    }

    /**
     * 주 사용 카테고리는 카드에만 둔다(카드가 아니면 조용히 비움). 값이 있으면 CATEGORY 코드인지 확인한다.
     * 발급기관처럼 미사용 코드도 허용한다 — 미사용이 된 기존 값을 수정 모달이 그대로 다시 보내도 저장이 막히지 않게.
     * 업로드 미리보기에서는 사용 중인 카테고리일 때만 기본값으로 쓴다 (ExpenseImportService)
     */
    private String normalizeDefaultCategoryCd(String accountTypeCd, String defaultCategoryCd) {
        String categoryCd = ACCOUNT_TYPE_CARD.equals(accountTypeCd) ? blankToNull(defaultCategoryCd) : null;
        if (categoryCd != null && !codeRepository.existsById(new CodeId(categoryCd, CATEGORY_GROUP_ID))) {
            throw new BusinessException("주 사용 카테고리가 올바르지 않습니다.");
        }
        return categoryCd;
    }

    /**
     * 발급기관·카드식별번호 검증. 카드 이용내역 업로드 때 (사용자, 발급기관, 3자리)로 계좌를 찾으므로
     * 3자리를 넣으면 발급기관이 필요하고, 같은 키의 계좌가 둘이면 안 된다(미사용 카드 포함, 삭제 제외).
     * accountId 는 수정 대상 자신을 중복에서 빼기 위한 값으로, 등록이면 null.
     */
    private void validateIssuerAndCardMatchNo(String userId, Long accountId, String issuerCd, String cardMatchNo) {
        if (cardMatchNo != null && issuerCd == null) {
            throw new BusinessException("카드번호 3자리를 입력하면 발급기관을 선택해야 합니다.");
        }
        // ISSUER_CD 는 FK 를 걸 수 없어(공통코드 PK 가 CODE_ID+GROUP_ID) 여기서 확인한다. 미사용 코드도 기존 값 유지를 위해 허용
        if (issuerCd != null && !codeRepository.existsById(new CodeId(issuerCd, ISSUER_GROUP_ID))) {
            throw new BusinessException("발급기관이 올바르지 않습니다.");
        }
        if (cardMatchNo == null) return;
        accountRepository.findByUserIdAndIssuerCdAndCardMatchNoAndDelAt(userId, issuerCd, cardMatchNo, "N")
                .filter(dup -> !dup.getAccountId().equals(accountId))
                .ifPresent(dup -> {
                    String unused = USE_Y.equals(dup.getUseAt()) ? "" : " (미사용 카드 포함)";
                    throw new BusinessException("같은 발급기관에 같은 번호의 카드 '" + dup.getAccountNm() + "'이(가) 이미 있습니다." + unused);
                });
    }

    /** 삭제되지 않은 사용자를 로그인ID로 조회, 없으면 예외 발생 */
    private User findActiveUser(String loginId) {
        return userRepository.findByLoginIdAndDelAt(loginId, "N")
                .orElseThrow(() -> new BusinessException("사용자를 찾을 수 없습니다."));
    }

    /** 본인 소유이면서 삭제되지 않은 계좌 조회, 없으면 예외 발생 */
    private Account findOwnedAccount(String userId, Long accountId) {
        return accountRepository.findById(accountId)
                .filter(a -> a.getUserId().equals(userId) && "N".equals(a.getDelAt()))
                .orElseThrow(() -> new BusinessException("계좌를 찾을 수 없습니다."));
    }

    /** Account 엔티티 목록을 계좌유형명을 채운 응답 DTO 목록으로 변환 */
    private List<AccountResponse> toResponses(List<Account> accounts) {
        Map<String, String> accountTypeNames = codeRepository.findByIdGroupId(ACCOUNT_TYPE_GROUP_ID).stream()
                .collect(Collectors.toMap(c -> c.getId().getCodeId(), Code::getCodeNm));
        Map<String, String> issuerNames = codeRepository.findByIdGroupId(ISSUER_GROUP_ID).stream()
                .collect(Collectors.toMap(c -> c.getId().getCodeId(), Code::getCodeNm));
        Map<String, String> categoryNames = codeRepository.findByIdGroupId(CATEGORY_GROUP_ID).stream()
                .collect(Collectors.toMap(c -> c.getId().getCodeId(), Code::getCodeNm));

        return accounts.stream()
                .map(a -> new AccountResponse(
                        a.getAccountId(),
                        a.getAccountTypeCd(),
                        accountTypeNames.getOrDefault(a.getAccountTypeCd(), a.getAccountTypeCd()),
                        a.getAccountNm(),
                        a.getIssuerCd(),
                        // 코드를 못 찾으면 null — buildOptionLabel 라벨에 코드ID 가 찍히지 않게 한다
                        a.getIssuerCd() == null ? null : issuerNames.get(a.getIssuerCd()),
                        a.getCardMatchNo(),
                        a.getDefaultCategoryCd(),
                        a.getDefaultCategoryCd() == null ? null : categoryNames.get(a.getDefaultCategoryCd()),
                        a.getMemo(),
                        a.getRgsDt(),
                        a.getUseAt()))
                .toList();
    }

    /** 빈 문자열은 NULL 로 저장한다 (선택 입력값) */
    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
