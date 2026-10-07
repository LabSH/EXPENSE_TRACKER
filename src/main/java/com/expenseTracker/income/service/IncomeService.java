package com.expenseTracker.income.service;

import com.expenseTracker.account.entity.Account;
import com.expenseTracker.account.repository.AccountRepository;
import com.expenseTracker.account.service.AccountService;
import com.expenseTracker.code.entity.Code;
import com.expenseTracker.code.repository.CodeRepository;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.income.dto.IncomeResponse;
import com.expenseTracker.income.dto.IncomeSummaryResponse;
import com.expenseTracker.income.dto.IncomeTypeSummaryResponse;
import com.expenseTracker.income.entity.Income;
import com.expenseTracker.income.repository.IncomeRepository;
import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class IncomeService {

    public static final String INCOME_TYPE_GROUP_ID = "INCOMETYPE";

    private final IncomeRepository incomeRepository;
    private final AccountRepository accountRepository;
    private final CodeRepository codeRepository;
    private final UserRepository userRepository;

    /** 지정한 월 안에서 키워드/입금계좌/소득종류 조건으로 검색 (빈 값 조건은 무시) */
    @Transactional(readOnly = true)
    public List<IncomeResponse> searchIncomes(String loginId, YearMonth yearMonth, String keyword, Long accountId, String incomeTypeCd) {
        User user = findActiveUser(loginId);
        return toResponses(incomeRepository.search(user.getUserId(), "N",
                yearMonth.atDay(1), yearMonth.atEndOfMonth(), keyword, accountId, incomeTypeCd));
    }

    /**
     * 월 요약. 검색 조건과 무관하게 해당 월 전체 기준으로 집계한다.
     * 필터를 태우면 일부 수입을 고정지출 전체와 비교하게 되어 "고정지출 대비"가 의미를 잃는다.
     * fixedExpenseTotal 은 Facade가 고정지출 도메인에서 구해 넘겨준다.
     */
    @Transactional(readOnly = true)
    public IncomeSummaryResponse findMonthSummary(String loginId, YearMonth yearMonth, BigDecimal fixedExpenseTotal) {
        User user = findActiveUser(loginId);
        List<Income> monthIncomes = incomeRepository.search(user.getUserId(), "N",
                yearMonth.atDay(1), yearMonth.atEndOfMonth(), "", null, "");
        YearMonth prevMonth = yearMonth.minusMonths(1);
        BigDecimal prevMonthTotal = incomeRepository.sumAmountBetween(user.getUserId(), "N",
                prevMonth.atDay(1), prevMonth.atEndOfMonth());

        BigDecimal monthTotal = monthIncomes.stream()
                .map(Income::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new IncomeSummaryResponse(
                monthTotal.setScale(0, RoundingMode.HALF_UP),
                prevMonthTotal.setScale(0, RoundingMode.HALF_UP),
                fixedExpenseTotal.setScale(0, RoundingMode.HALF_UP),
                monthTotal.subtract(fixedExpenseTotal).setScale(0, RoundingMode.HALF_UP),
                summarizeByType(monthIncomes));
    }

    /**
     * [from, to] 각 월의 수입 합계 (대시보드 추이용). 기간 전체를 한 번에 읽어 월별로 묶는다.
     * 수입이 없는 달도 0 으로 채워 오름차순으로 돌려준다.
     */
    @Transactional(readOnly = true)
    public Map<YearMonth, BigDecimal> sumMonthlyTotals(String loginId, YearMonth from, YearMonth to) {
        User user = findActiveUser(loginId);
        Map<YearMonth, BigDecimal> totals = new TreeMap<>();
        for (YearMonth m = from; !m.isAfter(to); m = m.plusMonths(1)) totals.put(m, BigDecimal.ZERO);

        incomeRepository.search(user.getUserId(), "N", from.atDay(1), to.atEndOfMonth(), "", null, "")
                .forEach(i -> totals.merge(YearMonth.from(i.getIncomeDt()), i.getAmount(), BigDecimal::add));
        totals.replaceAll((m, v) -> v.setScale(0, RoundingMode.HALF_UP));
        return totals;
    }

    /** 해당 월 수입 합계 (지출 화면 요약용) */
    @Transactional(readOnly = true)
    public BigDecimal sumMonthTotal(String loginId, YearMonth yearMonth) {
        User user = findActiveUser(loginId);
        return incomeRepository.sumAmountBetween(user.getUserId(), "N", yearMonth.atDay(1), yearMonth.atEndOfMonth())
                .setScale(0, RoundingMode.HALF_UP);
    }

    /** 소득종류별 합계·건수. 사용자당 한 달 수십 건 규모라 GROUP BY 쿼리 대신 메모리에서 집계한다 */
    private List<IncomeTypeSummaryResponse> summarizeByType(List<Income> incomes) {
        Map<String, String> incomeTypeNames = findIncomeTypeNames();
        Map<String, List<Income>> byType = incomes.stream()
                .collect(Collectors.groupingBy(Income::getIncomeTypeCd));

        return byType.entrySet().stream()
                .map(e -> new IncomeTypeSummaryResponse(
                        e.getKey(),
                        incomeTypeNames.getOrDefault(e.getKey(), e.getKey()),
                        e.getValue().stream().map(Income::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add)
                                .setScale(0, RoundingMode.HALF_UP),
                        e.getValue().size()))
                .sorted(Comparator.comparing(IncomeTypeSummaryResponse::amount).reversed()
                        .thenComparing(IncomeTypeSummaryResponse::incomeTypeCd))
                .toList();
    }

    /** 수입 등록 */
    @Transactional
    public IncomeResponse addIncome(String loginId, Long accountId, String incomeTypeCd, LocalDate incomeDt,
                                    BigDecimal amount, String content, String memo, String fileGroupId) {
        User user = findActiveUser(loginId);
        validateBankAccount(user.getUserId(), accountId, null);

        Income income = Income.builder()
                .userId(user.getUserId())
                .accountId(accountId)
                .incomeTypeCd(incomeTypeCd)
                .incomeDt(incomeDt)
                .amount(amount)
                .content(content)
                .memo(memo)
                .fileGroupId(fileGroupId)
                .useAt("Y")
                .delAt("N")
                .rgsUserId(loginId)
                .build();
        incomeRepository.save(income);

        return toResponses(List.of(income)).getFirst();
    }

    /** 수입 수정. 본인 소유이면서 삭제되지 않은 건만 수정 가능 */
    @Transactional
    public IncomeResponse updateIncome(String loginId, Long incomeId, Long accountId, String incomeTypeCd, LocalDate incomeDt,
                                       BigDecimal amount, String content, String memo, String fileGroupId) {
        User user = findActiveUser(loginId);
        Income income = findOwnedIncome(user.getUserId(), incomeId);
        validateBankAccount(user.getUserId(), accountId, income.getAccountId());

        income.setAccountId(accountId);
        income.setIncomeTypeCd(incomeTypeCd);
        income.setIncomeDt(incomeDt);
        income.setAmount(amount);
        income.setContent(content);
        income.setMemo(memo);
        income.setFileGroupId(fileGroupId);
        income.setUpdUserId(loginId);

        return toResponses(List.of(income)).getFirst();
    }

    /**
     * 수입 논리 삭제. 본인 소유이면서 삭제되지 않은 건만 삭제 가능하다.
     * 딸린 첨부파일을 함께 정리할 수 있도록 파일그룹ID를 반환한다.
     */
    @Transactional
    public String deleteIncome(String loginId, Long incomeId) {
        User user = findActiveUser(loginId);
        Income income = findOwnedIncome(user.getUserId(), incomeId);

        income.setDelAt("Y");
        income.setUpdUserId(loginId);

        return income.getFileGroupId();
    }

    /** 해당 계좌를 사용 중인(삭제되지 않은) 수입이 있는지 확인 */
    @Transactional(readOnly = true)
    public boolean isAccountInUse(Long accountId) {
        return incomeRepository.countByAccountIdAndDelAt(accountId, "N") > 0;
    }

    /** 삭제되지 않은 사용자를 로그인ID로 조회, 없으면 예외 발생 */
    private User findActiveUser(String loginId) {
        return userRepository.findByLoginIdAndDelAt(loginId, "N")
                .orElseThrow(() -> new BusinessException("사용자를 찾을 수 없습니다."));
    }

    /** 본인 소유이면서 삭제되지 않은 수입 조회, 없으면 예외 발생 */
    private Income findOwnedIncome(String userId, Long incomeId) {
        return incomeRepository.findById(incomeId)
                .filter(i -> i.getUserId().equals(userId) && "N".equals(i.getDelAt()))
                .orElseThrow(() -> new BusinessException("수입을 찾을 수 없습니다."));
    }

    /**
     * 입금계좌가 이 사용자의 '계좌' 유형인지 검증한다. (카드·현금은 입금계좌가 될 수 없음)
     * ACCOUNT_ID 에는 FK가 없어 타 사용자 계좌ID를 실어 보낼 수 있으므로, 여기가 유일한 방어선이다.
     * 미사용 계좌는 새로 고를 수 없고, 기존 내역이 원래 계좌(keepAccountId)를 그대로 두는 수정만 허용한다. 등록은 null.
     */
    private void validateBankAccount(String userId, Long accountId, Long keepAccountId) {
        if (accountId == null) return;
        Account account = accountRepository.findByAccountIdAndUserIdAndDelAt(accountId, userId, "N")
                .filter(a -> AccountService.ACCOUNT_TYPE_BANK.equals(a.getAccountTypeCd()))
                .orElseThrow(() -> new BusinessException("입금계좌를 찾을 수 없습니다."));
        if (!AccountService.USE_Y.equals(account.getUseAt()) && !accountId.equals(keepAccountId)) {
            throw new BusinessException("사용하지 않는 계좌는 선택할 수 없습니다.");
        }
    }

    /** INCOMETYPE 공통코드 ID → 코드명 */
    private Map<String, String> findIncomeTypeNames() {
        return codeRepository.findByIdGroupId(INCOME_TYPE_GROUP_ID).stream()
                .collect(Collectors.toMap(c -> c.getId().getCodeId(), Code::getCodeNm));
    }

    /** Income 엔티티 목록을 입금계좌명·소득종류명을 채운 응답 DTO 목록으로 변환 */
    private List<IncomeResponse> toResponses(List<Income> incomes) {
        // 참조된 계좌를 한 번에 조회해 항목 수만큼 SELECT가 나가지 않게 한다
        List<Long> accountIds = incomes.stream()
                .map(Income::getAccountId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, Account> accounts = accountRepository.findAllById(accountIds).stream()
                .collect(Collectors.toMap(Account::getAccountId, a -> a));
        Map<String, String> incomeTypeNames = findIncomeTypeNames();

        return incomes.stream()
                .map(income -> {
                    Account account = income.getAccountId() != null ? accounts.get(income.getAccountId()) : null;
                    return new IncomeResponse(
                            income.getIncomeId(),
                            income.getIncomeTypeCd(),
                            incomeTypeNames.getOrDefault(income.getIncomeTypeCd(), income.getIncomeTypeCd()),
                            income.getAccountId(),
                            account != null ? account.getAccountNm() : null,
                            income.getIncomeDt(),
                            income.getAmount(),
                            income.getContent(),
                            income.getMemo(),
                            income.getFileGroupId());
                })
                .toList();
    }
}
