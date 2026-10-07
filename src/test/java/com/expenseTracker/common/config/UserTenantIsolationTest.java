package com.expenseTracker.common.config;

import com.expenseTracker.account.repository.AccountRepository;
import com.expenseTracker.auth.security.LoginUser;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/**
 * @TenantId 가 실제 DB 조회에 USER_ID 조건을 자동으로 붙이는지 확인한다. (읽기 전용 — 데이터를 바꾸지 않는다)
 * 리포지토리 호출마다 세션이 새로 열리므로, 호출 직전의 로그인 사용자가 tenant 로 쓰인다.
 */
@SpringBootTest
class UserTenantIsolationTest {

    @Autowired
    private EntityManagerFactory emf;

    @Autowired
    private AccountRepository accountRepository;

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(String userId) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new LoginUser(userId, "tester", "x", true, List.of()), null, List.of()));
    }

    @Test
    void 남의_계좌는_ID_로_직접_조회해도_보이지_않는다() {
        // 네이티브 쿼리는 tenant 조건이 붙지 않으므로, 실제 계좌 하나의 (ID, 소유자) 를 고르는 데만 쓴다
        Object[] row;
        try (EntityManager em = emf.createEntityManager()) {
            List<?> rows = em.createNativeQuery("SELECT ACCOUNT_ID, USER_ID FROM TB_CO_ACCOUNT LIMIT 1").getResultList();
            assumeFalse(rows.isEmpty(), "계좌 데이터가 없어 검증을 건너뜀");
            row = (Object[]) rows.getFirst();
        }
        Long accountId = ((Number) row[0]).longValue();
        String ownerId = (String) row[1];

        loginAs(ownerId);
        assertThat(accountRepository.findById(accountId)).isPresent();

        loginAs("other-user");
        assertThat(accountRepository.findById(accountId)).isEmpty();
        assertThat(accountRepository.findAll()).isEmpty();
    }
}
