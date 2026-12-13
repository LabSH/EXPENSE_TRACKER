package com.expenseTracker.expense.controller;

import com.expenseTracker.expense.dto.AddExpenseRequest;
import com.expenseTracker.expense.dto.ExpenseImportPreviewResponse;
import com.expenseTracker.expense.dto.ExpenseImportResultResponse;
import com.expenseTracker.expense.dto.ImportExpenseRequest;
import com.expenseTracker.expense.dto.ExpenseResponse;
import com.expenseTracker.expense.dto.ExpenseSummaryResponse;
import com.expenseTracker.expense.facade.ExpenseFacade;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.YearMonth;
import java.util.List;

@Controller
@RequiredArgsConstructor
public class ExpenseController {

    private final ExpenseFacade expenseFacade;

    /** 지출 페이지 뷰 반환. 월을 지정하지 않으면 이번 달 */
    @GetMapping("/expense")
    public String index(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth yearMonth,
                        HttpServletRequest request, Model model, Authentication auth) {
        if (!isHtmxRequest(request)) return "redirect:/";

        YearMonth ym = yearMonth != null ? yearMonth : YearMonth.now();
        model.addAttribute("yearMonth", ym.toString());
        model.addAttribute("expenses", expenseFacade.searchExpenses(auth.getName(), ym, "", null, ""));
        model.addAttribute("summary", expenseFacade.findMonthSummary(auth.getName(), ym));
        model.addAttribute("accountOptions", expenseFacade.findAccountOptions(auth.getName()));
        model.addAttribute("accountFilterOptions", expenseFacade.findAccountFilterOptions(auth.getName()));
        model.addAttribute("cardAccountIds", expenseFacade.findCardAccountIds(auth.getName()));
        model.addAttribute("importIssuerCds", expenseFacade.findImportIssuerCds());
        return "expense/index :: content";
    }

    /** 지정한 월에 청구분이 있는 지출을 키워드/결제수단/카테고리 조건으로 조회 */
    @GetMapping("/expense/data")
    @ResponseBody
    public List<ExpenseResponse> search(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth yearMonth,
                                        @RequestParam(defaultValue = "") String keyword,
                                        @RequestParam(required = false) Long accountId,
                                        @RequestParam(defaultValue = "") String categoryCd,
                                        Authentication auth) {
        return expenseFacade.searchExpenses(auth.getName(), yearMonth, keyword, accountId, categoryCd);
    }

    /** 지출 우측 패널 월 요약 — 목록 검색 조건과 무관하게 해당 월 전체 기준 */
    @GetMapping("/expense/summary")
    @ResponseBody
    public ExpenseSummaryResponse summary(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth yearMonth,
                                          Authentication auth) {
        return expenseFacade.findMonthSummary(auth.getName(), yearMonth);
    }

    /** 승인내역 페이지 뷰 반환 — 카드 업로드로 들어온 결제확정 전 승인 건. 수정·삭제는 지출 API(PUT/DELETE /expense/{id})를 쓴다 */
    @GetMapping("/expense/approval")
    public String approval(HttpServletRequest request) {
        if (!isHtmxRequest(request)) return "redirect:/";

        return "expense/approval :: content";
    }

    /** 승인내역 목록 — 화면이 열릴 때와 수정·삭제 후에 불러온다 */
    @GetMapping("/expense/approval/data")
    @ResponseBody
    public List<ExpenseResponse> approvalData(Authentication auth) {
        return expenseFacade.findApprovals(auth.getName());
    }

    /** 지출 등록 */
    @PostMapping("/expense")
    @ResponseBody
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseResponse add(@Valid @RequestBody AddExpenseRequest req, Authentication auth) {
        return expenseFacade.addExpense(auth.getName(), req);
    }

    /** 지출 수정 */
    @PutMapping("/expense/{id}")
    @ResponseBody
    public ExpenseResponse update(@PathVariable Long id, @Valid @RequestBody AddExpenseRequest req, Authentication auth) {
        return expenseFacade.updateExpense(auth.getName(), id, req);
    }

    /** 카드 이용내역 엑셀 업로드 미리보기 (등록하지 않음). issuerCd 는 사용자가 고른 카드사(발급기관 코드) */
    @PostMapping(value = "/expense/import/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseBody
    public ExpenseImportPreviewResponse previewImport(@RequestParam("issuerCd") String issuerCd,
                                                      @RequestPart("file") MultipartFile file, Authentication auth) {
        return expenseFacade.previewImport(auth.getName(), issuerCd, file);
    }

    /** 카드 이용내역 최종 등록 — 같은 파일 + 사용자가 고른 행·카테고리·카드 연결(payload JSON) */
    @PostMapping(value = "/expense/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseBody
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseImportResultResponse addImported(@RequestParam("issuerCd") String issuerCd,
                                                   @RequestPart("file") MultipartFile file,
                                                   @Valid @RequestPart("payload") ImportExpenseRequest req,
                                                   Authentication auth) {
        return expenseFacade.addImportedExpenses(auth.getName(), issuerCd, file, req);
    }

    /** 지출 삭제 */
    @DeleteMapping("/expense/{id}")
    @ResponseBody
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication auth) {
        expenseFacade.deleteExpense(auth.getName(), id);
    }

    /** HTMX 요청 여부 판별 */
    private boolean isHtmxRequest(HttpServletRequest request) {
        return "true".equals(request.getHeader("HX-Request"));
    }
}
