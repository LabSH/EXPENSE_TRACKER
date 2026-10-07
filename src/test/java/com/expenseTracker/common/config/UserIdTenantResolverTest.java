package com.expenseTracker.common.config;

import com.expenseTracker.auth.security.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 업무 데이터 tenant 값은 로그인 사용자의 USER_ID 이고, 그 외 상황은 어떤 데이터와도 맞지 않는 값으로 닫힌다 */
class UserIdTenantResolverTest {

    private final UserIdTenantResolver resolver = new UserIdTenantResolver();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void login(Object principal) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    @Test
    void 로그인_사용자의_USER_ID_를_돌려준다() {
        login(new LoginUser("user-1", "tester", "x", true, List.of()));
        assertThat(resolver.resolveCurrentTenantIdentifier()).isEqualTo("user-1");
    }

    @Test
    void 비로그인이나_USER_ID_없는_이전_세션이면_어떤_사용자와도_맞지_않는_값을_돌려준다() {
        assertThat(resolver.resolveCurrentTenantIdentifier()).isEqualTo("ANONYMOUS");

        login(User.withUsername("tester").password("x").authorities(List.of()).build());
        assertThat(resolver.resolveCurrentTenantIdentifier()).isEqualTo("ANONYMOUS");
    }
}
