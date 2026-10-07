package com.expenseTracker.common.config;

import com.expenseTracker.auth.security.LoginUser;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 업무 엔티티(@TenantId userId)의 tenant 값으로 현재 로그인 사용자의 USER_ID 를 돌려준다.
 * Hibernate 가 조회(findById 포함)·수정·삭제에 USER_ID 조건을 자동으로 붙이고, 저장 시 값을 채우거나 다른 값이면 막는다.
 * 공통/관리 데이터(Code, User, SysLog 등)는 @TenantId 가 없어 영향받지 않는다.
 */
@Component
public class UserIdTenantResolver implements CurrentTenantIdentifierResolver<String>, HibernatePropertiesCustomizer {

    // 비로그인·초기화·이전 형식 세션용. 어떤 USER_ID 와도 일치하지 않아 업무 데이터는 조회·저장되지 않는다 (fail-closed)
    private static final String ANONYMOUS = "ANONYMOUS";

    /** 현재 로그인 사용자의 USER_ID, 없으면 ANONYMOUS */
    @Override
    public String resolveCurrentTenantIdentifier() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof LoginUser loginUser && loginUser.getUserId() != null) {
            return loginUser.getUserId();
        }
        return ANONYMOUS;
    }

    /** Spring 은 getCurrentSession() 을 쓰지 않으므로 기존 세션 검증은 하지 않는다 */
    @Override
    public boolean validateExistingCurrentSessions() {
        return false;
    }

    /** 이 resolver 를 Hibernate 에 등록 */
    @Override
    public void customize(Map<String, Object> hibernateProperties) {
        hibernateProperties.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, this);
    }
}
