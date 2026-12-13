package com.expenseTracker.auth.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class LoginController {

    // 회원가입 허용 여부 — 꺼져 있으면 로그인 화면의 가입 안내를 숨긴다 (UserController 와 같은 설정)
    @Value("${app.signup.enabled:false}")
    private boolean signupEnabled;

    /** 로그인 페이지 뷰 반환 */
    @GetMapping("/login")
    public String loginPage(Model model) {
        model.addAttribute("signupEnabled", signupEnabled);
        return "login/index";
    }
}
