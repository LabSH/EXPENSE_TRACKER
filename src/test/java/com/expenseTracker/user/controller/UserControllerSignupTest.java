package com.expenseTracker.user.controller;

import com.expenseTracker.user.model.UserJoinForm;
import com.expenseTracker.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 회원가입 비활성화(app.signup.enabled=false) — 화면은 로그인으로, 가입 처리·중복 확인은 404 */
class UserControllerSignupTest {

    private UserService userService;
    private UserController controller;

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        controller = new UserController(userService);
    }

    private void signupEnabled(boolean enabled) {
        ReflectionTestUtils.setField(controller, "signupEnabled", enabled);
    }

    @Test
    void 가입이_꺼져_있으면_가입_화면은_로그인으로_돌려보낸다() {
        signupEnabled(false);

        assertThat(controller.joinForm(new ExtendedModelMap())).isEqualTo("redirect:/login");
    }

    @Test
    void 가입이_꺼져_있으면_가입_처리는_404이고_계정을_만들지_않는다() {
        signupEnabled(false);
        UserJoinForm form = UserJoinForm.builder().build();

        assertThatThrownBy(() -> controller.join(form, new BeanPropertyBindingResult(form, "joinForm"), new ExtendedModelMap()))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        verify(userService, never()).join(any());
    }

    @Test
    void 가입이_꺼져_있으면_아이디_중복_확인도_404이다() {
        signupEnabled(false);

        assertThatThrownBy(() -> controller.checkLoginId("someone"))
                .isInstanceOf(ResponseStatusException.class);
        verify(userService, never()).isLoginIdDuplicate(anyString());
    }

    @Test
    void 가입이_켜져_있으면_가입_화면을_보여준다() {
        signupEnabled(true);

        assertThat(controller.joinForm(new ExtendedModelMap())).isEqualTo("user/join");
    }
}
