package com.expenseTracker.user.controller;

import com.expenseTracker.common.dto.AjaxResponse;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.user.model.UserJoinForm;
import com.expenseTracker.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    // 회원가입 허용 여부 (application.properties 의 app.signup.enabled). 꺼져 있으면 가입 경로를 모두 막는다
    @Value("${app.signup.enabled:false}")
    private boolean signupEnabled;

    /** 회원가입 페이지 뷰 반환. 가입이 꺼져 있으면 로그인 화면으로 돌려보낸다 */
    @GetMapping("/join")
    public String joinForm(Model model) {
        if (!signupEnabled) return "redirect:/login";
        model.addAttribute("joinForm", UserJoinForm.builder().build());
        return "user/join";
    }

    /** 회원가입 처리 */
    @PostMapping("/join")
    public String join(@Valid @ModelAttribute("joinForm") UserJoinForm form,
                       BindingResult bindingResult,
                       Model model) {
        validateSignupEnabled();
        if (bindingResult.hasErrors()) {
            return "user/join";
        }
        try {
            userService.join(form);
        } catch (BusinessException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return "user/join";
        }
        return "redirect:/login?joined";
    }

    /** 로그인한 사용자 본인 정보 조회 (내 정보) */
    @GetMapping("/ajax/me")
    @ResponseBody
    public AjaxResponse findMyInfo(Authentication authentication) {
        return AjaxResponse.success(userService.findMyInfo(authentication.getName()), null);
    }

    /** 아이디 중복 확인 (회원가입 화면 전용) */
    @GetMapping("/check-loginid")
    @ResponseBody
    public boolean checkLoginId(@RequestParam String loginId) {
        validateSignupEnabled();
        return !userService.isLoginIdDuplicate(loginId);
    }

    /** 가입이 꺼져 있으면 화면을 거치지 않은 직접 요청도 404 로 막는다 (계정 생성·아이디 존재 여부 확인 차단) */
    private void validateSignupEnabled() {
        if (!signupEnabled) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
