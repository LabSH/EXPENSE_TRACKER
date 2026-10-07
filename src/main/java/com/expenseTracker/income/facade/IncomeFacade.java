package com.expenseTracker.income.facade;

import com.expenseTracker.account.service.AccountService;
import com.expenseTracker.attachfile.service.AttachFileService;
import com.expenseTracker.code.dto.CodeResponse;
import com.expenseTracker.fixedexpense.service.FixedExpenseService;
import com.expenseTracker.income.dto.AddIncomeRequest;
import com.expenseTracker.income.dto.IncomeResponse;
import com.expenseTracker.income.dto.IncomeSummaryResponse;
import com.expenseTracker.income.service.IncomeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.List;

/** 수입 화면에서 필요한 수입·계좌·고정지출·첨부파일 서비스 호출을 조합한다. */
@Service
@RequiredArgsConstructor
public class IncomeFacade {

    private final IncomeService incomeService;
    private final AccountService accountService;
    private final FixedExpenseService fixedExpenseService;
    private final AttachFileService attachFileService;

    /** 지정한 월 안에서 키워드/입금계좌/소득종류 조건으로 수입 검색 */
    public List<IncomeResponse> searchIncomes(String loginId, YearMonth yearMonth, String keyword, Long accountId, String incomeTypeCd) {
        return incomeService.searchIncomes(loginId, yearMonth, keyword, accountId, incomeTypeCd);
    }

    /** 월 요약 — 그 달의 고정지출 결제 예정 합계를 함께 실어 "고정지출 대비"를 계산한다 */
    public IncomeSummaryResponse findMonthSummary(String loginId, YearMonth yearMonth) {
        return incomeService.findMonthSummary(loginId, yearMonth,
                fixedExpenseService.calculateMonthlyTotal(loginId, yearMonth));
    }

    /** 입금계좌 입력 드롭다운 옵션 — 계좌·카드 중 사용 중인 '계좌' 유형만 */
    public List<CodeResponse> findAccountOptions(String loginId) {
        return accountService.findMyAccountOptions(loginId, AccountService.ACCOUNT_TYPE_BANK);
    }

    /** 입금계좌 필터 드롭다운 옵션 — 과거 내역 검색용이라 미사용 '계좌'까지 포함 */
    public List<CodeResponse> findAccountFilterOptions(String loginId) {
        return accountService.findMyAccountFilterOptions(loginId, AccountService.ACCOUNT_TYPE_BANK);
    }

    /** 수입 등록 */
    public IncomeResponse addIncome(String loginId, AddIncomeRequest req) {
        attachFileService.validateGroupOwner(req.fileGroupId(), loginId);
        return incomeService.addIncome(loginId, req.accountId(), req.incomeTypeCd(), req.incomeDt(),
                req.amount(), req.content(), req.memo(), req.fileGroupId());
    }

    /** 수입 수정 */
    public IncomeResponse updateIncome(String loginId, Long incomeId, AddIncomeRequest req) {
        attachFileService.validateGroupOwner(req.fileGroupId(), loginId);
        return incomeService.updateIncome(loginId, incomeId, req.accountId(), req.incomeTypeCd(), req.incomeDt(),
                req.amount(), req.content(), req.memo(), req.fileGroupId());
    }

    /**
     * 수입을 논리 삭제하고 딸린 첨부파일도 함께 논리 삭제한다.
     * 수입만 지워지고 첨부파일이 남는 일이 없도록 한 트랜잭션으로 묶는다.
     */
    @Transactional
    public void deleteIncome(String loginId, Long incomeId) {
        String fileGroupId = incomeService.deleteIncome(loginId, incomeId);
        if (fileGroupId != null && !fileGroupId.isBlank()) {
            attachFileService.deleteByGroup(fileGroupId, loginId);
        }
    }
}
