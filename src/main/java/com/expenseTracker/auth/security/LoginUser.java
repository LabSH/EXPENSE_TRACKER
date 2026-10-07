package com.expenseTracker.auth.security;

import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;

/**
 * 로그인 사용자 principal. 기본 User(loginId 기준)에 TB_CO_USER.USER_ID 를 함께 담는다.
 * USER_ID 는 Hibernate tenant 식별자(UserIdTenantResolver)로 쓰여, 업무 엔티티 조회에 사용자 조건을 자동으로 붙인다.
 */
@Getter
public class LoginUser extends User {

    private final String userId;

    /** USER_ID 와 로그인 정보를 담은 principal 생성 */
    public LoginUser(String userId, String loginId, String password, boolean enabled,
                     Collection<? extends GrantedAuthority> authorities) {
        super(loginId, password, enabled, true, true, true, authorities);
        this.userId = userId;
    }
}
