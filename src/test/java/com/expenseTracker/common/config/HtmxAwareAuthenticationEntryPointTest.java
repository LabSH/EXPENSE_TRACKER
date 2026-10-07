package com.expenseTracker.common.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/** 세션이 없을 때 htmx·JSON·페이지 요청을 각각 맞는 방식으로 로그인에 보낸다 */
class HtmxAwareAuthenticationEntryPointTest {

    private final HtmxAwareAuthenticationEntryPoint entryPoint = new HtmxAwareAuthenticationEntryPoint(JsonMapper.builder().build());
    private final InsufficientAuthenticationException ex = new InsufficientAuthenticationException("no session");

    @Test
    void htmx_요청은_HX_Redirect로_창_전체를_로그인으로_보낸다() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/income");
        req.addHeader("HX-Request", "true");
        MockHttpServletResponse res = new MockHttpServletResponse();

        entryPoint.commence(req, res, ex);

        assertThat(res.getStatus()).isEqualTo(401);
        assertThat(res.getHeader("HX-Redirect")).isEqualTo("/login");
        assertThat(res.getContentAsString()).isEmpty();
    }

    @Test
    void JSON_요청은_401과_AjaxResponse_실패를_준다() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/income/data");
        req.setContentType("application/json");
        MockHttpServletResponse res = new MockHttpServletResponse();

        entryPoint.commence(req, res, ex);

        assertThat(res.getStatus()).isEqualTo(401);
        assertThat(res.getContentType()).startsWith("application/json");
        assertThat(res.getContentAsString()).contains("\"success\":false").contains(HtmxAwareAuthenticationEntryPoint.SESSION_EXPIRED_MESSAGE);
    }

    @Test
    void 일반_페이지_요청은_기존처럼_로그인으로_리다이렉트한다() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/");
        MockHttpServletResponse res = new MockHttpServletResponse();

        entryPoint.commence(req, res, ex);

        assertThat(res.getStatus()).isEqualTo(302);
        assertThat(res.getRedirectedUrl()).endsWith("/login");
    }
}
