package com.expenseTracker.user.service;

import com.expenseTracker.code.entity.CodeId;
import com.expenseTracker.code.repository.CodeRepository;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 관리자 사용자 관리 — 권한 코드는 ROLE 공통코드만, 본인 계정은 강등·비활성·삭제할 수 없다 */
class UserAdminServiceSecurityTest {

    private static final String ADMIN_LOGIN_ID = "admin";

    private UserRepository userRepository;
    private CodeRepository codeRepository;
    private UserAdminService service;
    private User self;
    private User other;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        codeRepository = mock(CodeRepository.class);
        service = new UserAdminService(userRepository, mock(PasswordEncoder.class), codeRepository);

        self = User.builder().userId("u-admin").loginId(ADMIN_LOGIN_ID).roleCd("ROLE_ADMIN").useAt("Y").delAt("N").build();
        other = User.builder().userId("u-1").loginId("tester").roleCd("ROLE_USER").useAt("Y").delAt("N").build();
        when(userRepository.findById("u-admin")).thenReturn(Optional.of(self));
        when(userRepository.findById("u-1")).thenReturn(Optional.of(other));
        when(codeRepository.existsById(CodeId.builder().groupId("ROLE").codeId("ROLE_ADMIN").build())).thenReturn(true);
    }

    @Test
    void 공통코드에_없는_권한은_줄_수_없다() {
        assertThatThrownBy(() -> service.updateRole("u-1", "ROLE_SUPER", ADMIN_LOGIN_ID))
                .isInstanceOf(BusinessException.class).hasMessage("존재하지 않는 권한입니다.");
        assertThat(other.getRoleCd()).isEqualTo("ROLE_USER");

        assertThatThrownBy(() -> service.addUser("newbie", "password1", "신규", null, "ROLE_SUPER", ADMIN_LOGIN_ID))
                .isInstanceOf(BusinessException.class).hasMessage("존재하지 않는 권한입니다.");
        verify(userRepository, never()).save(any());
    }

    @Test
    void 본인_계정은_강등_비활성_삭제할_수_없다() {
        assertThatThrownBy(() -> service.updateRole("u-admin", "ROLE_ADMIN", ADMIN_LOGIN_ID))
                .isInstanceOf(BusinessException.class).hasMessage("본인 계정의 권한은 바꿀 수 없습니다.");
        assertThatThrownBy(() -> service.updateStatus("u-admin", ADMIN_LOGIN_ID))
                .isInstanceOf(BusinessException.class).hasMessage("본인 계정은 비활성으로 바꿀 수 없습니다.");
        assertThatThrownBy(() -> service.deleteUser("u-admin", ADMIN_LOGIN_ID))
                .isInstanceOf(BusinessException.class).hasMessage("본인 계정은 삭제할 수 없습니다.");
        assertThat(self.getUseAt()).isEqualTo("Y");
        assertThat(self.getDelAt()).isEqualTo("N");
    }

    @Test
    void 다른_사용자의_권한은_공통코드_값으로_바꿀_수_있다() {
        service.updateRole("u-1", "ROLE_ADMIN", ADMIN_LOGIN_ID);

        assertThat(other.getRoleCd()).isEqualTo("ROLE_ADMIN");
    }
}
