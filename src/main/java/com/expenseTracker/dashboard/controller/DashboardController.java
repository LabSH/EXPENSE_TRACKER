package com.expenseTracker.dashboard.controller;

import com.expenseTracker.dashboard.dto.DashboardResponse;
import com.expenseTracker.dashboard.facade.DashboardFacade;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.time.YearMonth;

@Controller
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardFacade dashboardFacade;

    /** 메인 페이지 — 첫 화면이 대시보드 조각을 바로 포함하므로(index.html) 대시보드 데이터를 함께 싣는다 */
    @GetMapping("/")
    public String index(Model model, Authentication auth) {
        addDashboardModel(model, auth.getName(), YearMonth.now());
        return "index";
    }

    /** 대시보드 조각 뷰 반환. 월이 없거나 이번 달 이후면 이번 달로 맞춘다 (페이지 요청은 오류 화면 대신 보정) */
    @GetMapping("/dashboard")
    public String dashboard(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth yearMonth,
                            HttpServletRequest request, Model model, Authentication auth) {
        if (!isHtmxRequest(request)) return "redirect:/";

        YearMonth now = YearMonth.now();
        YearMonth ym = yearMonth == null || yearMonth.isAfter(now) ? now : yearMonth;
        addDashboardModel(model, auth.getName(), ym);
        return "dashboard/index :: content";
    }

    /** 대시보드 데이터 조회 (월 이동용). 이번 달 이후 월은 거부한다 */
    @GetMapping("/dashboard/data")
    @ResponseBody
    public DashboardResponse data(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth yearMonth, Authentication auth) {
        return dashboardFacade.findDashboard(auth.getName(), yearMonth);
    }

    /** 대시보드 화면 모델 — 선택한 월, 서버 기준 이번 달(다음 달 버튼 판단용), 화면 데이터 */
    private void addDashboardModel(Model model, String loginId, YearMonth yearMonth) {
        model.addAttribute("yearMonth", yearMonth.toString());
        model.addAttribute("currentYearMonth", YearMonth.now().toString());
        model.addAttribute("dashboard", dashboardFacade.findDashboard(loginId, yearMonth));
    }

    /** HTMX 요청 여부 판별 */
    private boolean isHtmxRequest(HttpServletRequest request) {
        return "true".equals(request.getHeader("HX-Request"));
    }
}
