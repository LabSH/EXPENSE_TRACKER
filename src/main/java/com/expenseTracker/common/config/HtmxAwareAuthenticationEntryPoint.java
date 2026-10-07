package com.expenseTracker.common.config;

import com.expenseTracker.common.dto.AjaxResponse;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 로그인하지 않은(세션이 만료된) 요청을 요청 종류에 맞게 로그인으로 보낸다.
 *
 * 기본 동작(302 → /login)은 XHR 이 리다이렉트를 몰래 따라가 로그인 페이지 HTML 을 받게 만든다.
 *  - htmx 화면 전환: 그 HTML 이 #main-content 에만 들어가 사이드바가 남은 채 로그인 화면이 보인다
 *    → HX-Redirect 헤더로 창 전체를 /login 으로 옮긴다.
 *  - JSON Ajax(requestJson): HTML 을 JSON 으로 읽다 실패한다
 *    → 401 + AjaxResponse 형태로 응답해 화면이 로그인으로 보낼 수 있게 한다.
 *  - 그 외(주소창 진입 등): 기존처럼 /login 으로 리다이렉트한다.
 */
@Component
@RequiredArgsConstructor
public class HtmxAwareAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final String LOGIN_URL = "/login";
    private static final String HX_REQUEST = "HX-Request";
    private static final String HX_REDIRECT = "HX-Redirect";
    static final String SESSION_EXPIRED_MESSAGE = "로그인이 만료되었습니다. 다시 로그인해 주세요.";

    private final ObjectMapper objectMapper;

    private final AuthenticationEntryPoint pageEntryPoint = new LoginUrlAuthenticationEntryPoint(LOGIN_URL);

    /** 요청 종류(htmx / JSON / 페이지)에 따라 로그인으로 보내는 방식을 고른다 */
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
            throws IOException, ServletException {
        if ("true".equals(request.getHeader(HX_REQUEST))) {
            // htmx 는 상태 코드보다 먼저 HX-Redirect 를 처리하므로 401 이어도 창 전체가 이동한다
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.setHeader(HX_REDIRECT, request.getContextPath() + LOGIN_URL);
            return;
        }
        if (isJsonRequest(request)) {
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            objectMapper.writeValue(response.getWriter(), AjaxResponse.fail(SESSION_EXPIRED_MESSAGE));
            return;
        }
        pageEntryPoint.commence(request, response, authException);
    }

    /** requestJson 은 GET 에도 Content-Type: application/json 을 붙인다. Accept 로 JSON 을 원하는 요청도 포함한다 */
    private boolean isJsonRequest(HttpServletRequest request) {
        String contentType = request.getContentType();
        String accept = request.getHeader("Accept");
        return (contentType != null && contentType.startsWith(MediaType.APPLICATION_JSON_VALUE))
                || (accept != null && accept.contains(MediaType.APPLICATION_JSON_VALUE));
    }
}
