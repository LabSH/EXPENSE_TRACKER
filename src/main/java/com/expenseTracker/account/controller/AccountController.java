package com.expenseTracker.account.controller;

import com.expenseTracker.account.dto.AccountOverviewResponse;
import com.expenseTracker.account.dto.AccountResponse;
import com.expenseTracker.account.dto.AddAccountRequest;
import com.expenseTracker.account.dto.ChangeAccountUseRequest;
import com.expenseTracker.account.facade.AccountFacade;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

/**
 * 계좌·카드 관리 화면(account/index)과 JSON API.
 * 계좌유형 옵션은 CodeModelAdvice 가 주입하는 codes['ACCOUNTTYPE'] 를 화면에서 그대로 쓴다.
 */
@Controller
@RequiredArgsConstructor
public class AccountController {

    private final AccountFacade accountFacade;

    /** 계좌·카드관리 페이지(HTMX 조각) 뷰 반환 */
    @GetMapping("/account")
    public String index(HttpServletRequest request) {
        if (!"true".equals(request.getHeader("HX-Request"))) return "redirect:/";
        return "account/index :: content";
    }

    /** 로그인한 사용자의 계좌·카드 목록과 결제수단별 고정지출 요약 조회 */
    @GetMapping("/account/data")
    @ResponseBody
    public AccountOverviewResponse list(Authentication auth) {
        return accountFacade.findMyAccountOverview(auth.getName());
    }

    /** 계좌·카드 등록 */
    @PostMapping("/account")
    @ResponseBody
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse add(@Valid @RequestBody AddAccountRequest req, Authentication auth) {
        return accountFacade.addAccount(auth.getName(), req);
    }

    /** 계좌·카드 수정 */
    @PutMapping("/account/{id}")
    @ResponseBody
    public AccountResponse update(@PathVariable Long id, @Valid @RequestBody AddAccountRequest req, Authentication auth) {
        return accountFacade.updateAccount(auth.getName(), id, req);
    }

    /** 계좌·카드 사용여부 전환 (Y=사용, N=미사용) */
    @PatchMapping("/account/{id}/use-at")
    @ResponseBody
    public AccountResponse changeUse(@PathVariable Long id, @Valid @RequestBody ChangeAccountUseRequest req, Authentication auth) {
        return accountFacade.changeAccountUse(auth.getName(), id, req.useAt());
    }

    /** 계좌·카드 삭제 */
    @DeleteMapping("/account/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication auth) {
        accountFacade.deleteAccount(auth.getName(), id);
    }
}
