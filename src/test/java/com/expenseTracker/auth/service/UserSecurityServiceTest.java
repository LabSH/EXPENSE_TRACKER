package com.expenseTracker.auth.service;

import com.expenseTracker.auth.security.LoginUser;
import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 비활성(USE_AT=N) 계정은 로그인할 수 없고, 로그인 principal 은 USER_ID 를 담는다 */
class UserSecurityServiceTest {

    private UserDetails load(String useAt) {
        UserRepository repo = mock(UserRepository.class);
        when(repo.findByLoginIdAndDelAt("tester", "N")).thenReturn(Optional.of(User.builder()
                .userId("user-1").loginId("tester").passwd("{bcrypt}x").roleCd("ROLE_USER").useAt(useAt).delAt("N").build()));
        return new UserSecurityService(repo).loadUserByUsername("tester");
    }

    @Test
    void 활성_계정만_로그인할_수_있다() {
        assertThat(load("Y").isEnabled()).isTrue();
        assertThat(load("N").isEnabled()).isFalse();
    }

    @Test
    void 로그인_principal_에_USER_ID_가_담긴다() {
        // 업무 데이터의 사용자 조건(tenant)으로 쓰이므로 loginId 와 별도로 USER_ID 를 들고 있어야 한다
        UserDetails principal = load("Y");
        assertThat(principal).isInstanceOf(LoginUser.class);
        assertThat(((LoginUser) principal).getUserId()).isEqualTo("user-1");
        assertThat(principal.getUsername()).isEqualTo("tester");
    }
}
