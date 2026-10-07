package com.expenseTracker.user.model;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** 회원가입 폼의 이메일은 선택 항목이므로 비워 두면 검증을 통과해야 한다 */
class UserJoinFormTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void 이메일을_비워_제출하면_검증을_통과한다() {
        // 폼에서 빈 입력은 null 이 아니라 빈 문자열("")로 넘어온다
        assertThat(validator.validateValue(UserJoinForm.class, "email", "")).isEmpty();
        assertThat(validator.validateValue(UserJoinForm.class, "email", null)).isEmpty();
    }

    @Test
    void 이메일을_입력했다면_형식을_검증한다() {
        assertThat(validator.validateValue(UserJoinForm.class, "email", "you@example.com")).isEmpty();
        assertThat(validator.validateValue(UserJoinForm.class, "email", "not-an-email")).isNotEmpty();
    }
}
