package com.expenseTracker.income.controller;

import com.expenseTracker.income.dto.AddIncomeRequest;
import com.expenseTracker.income.dto.IncomeResponse;
import com.expenseTracker.income.dto.IncomeSummaryResponse;
import com.expenseTracker.income.facade.IncomeFacade;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

@Controller
@RequiredArgsConstructor
public class IncomeController {

    private final IncomeFacade incomeFacade;

    /** 수입 페이지 뷰 반환. 월을 지정하지 않으면 이번 달 */
    @GetMapping("/income")
    public String index(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth yearMonth,
                        HttpServletRequest request, Model model, Authentication auth) {
        if (!isHtmxRequest(request)) return "redirect:/";

        YearMonth ym = yearMonth != null ? yearMonth : YearMonth.now();
        model.addAttribute("yearMonth", ym.toString());
        model.addAttribute("incomes", incomeFacade.searchIncomes(auth.getName(), ym, "", null, ""));
        model.addAttribute("summary", incomeFacade.findMonthSummary(auth.getName(), ym));
        model.addAttribute("accountOptions", incomeFacade.findAccountOptions(auth.getName()));
        model.addAttribute("accountFilterOptions", incomeFacade.findAccountFilterOptions(auth.getName()));
        return "income/index :: content";
    }

    /** 지정한 월 안에서 키워드/입금계좌/소득종류 조건으로 수입 조회 */
    @GetMapping("/income/data")
    @ResponseBody
    public List<IncomeResponse> search(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth yearMonth,
                                       @RequestParam(defaultValue = "") String keyword,
                                       @RequestParam(required = false) Long accountId,
                                       @RequestParam(defaultValue = "") String incomeTypeCd,
                                       Authentication auth) {
        return incomeFacade.searchIncomes(auth.getName(), yearMonth, keyword, accountId, incomeTypeCd);
    }

    /** 수입 우측 패널 월 요약 — 목록 검색 조건과 무관하게 해당 월 전체 기준 (고정지출 /upcoming 과 의도적으로 다름) */
    @GetMapping("/income/summary")
    @ResponseBody
    public IncomeSummaryResponse summary(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth yearMonth,
                                         Authentication auth) {
        return incomeFacade.findMonthSummary(auth.getName(), yearMonth);
    }

    /** 수입 등록 */
    @PostMapping("/income")
    @ResponseBody
    @ResponseStatus(HttpStatus.CREATED)
    public IncomeResponse add(@Valid @RequestBody AddIncomeRequest req, Authentication auth) {
        return incomeFacade.addIncome(auth.getName(), req);
    }

    /** 수입 수정 */
    @PutMapping("/income/{id}")
    @ResponseBody
    public IncomeResponse update(@PathVariable Long id, @Valid @RequestBody AddIncomeRequest req, Authentication auth) {
        return incomeFacade.updateIncome(auth.getName(), id, req);
    }

    /** 수입 삭제 */
    @DeleteMapping("/income/{id}")
    @ResponseBody
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication auth) {
        incomeFacade.deleteIncome(auth.getName(), id);
    }

    /** HTMX 요청 여부 판별 */
    private boolean isHtmxRequest(HttpServletRequest request) {
        return "true".equals(request.getHeader("HX-Request"));
    }
}
