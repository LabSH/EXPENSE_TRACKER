package com.expenseTracker.common.init;

import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 개발계 전용 — 초기 관리자 계정(admin/admin)을 만든다.
 * 비밀번호가 공개된 계정이라 운영계에서는 만들지 않는다 (운영 관리자는 필요할 때 DB 로 직접 등록).
 */
@Profile("dev")
@Component
@RequiredArgsConstructor
public class DefaultDataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /** 앱 시작 시 초기 관리자 계정이 없으면 자동 생성 */
    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.findByLoginIdAndDelAt("admin", "N").isEmpty()) {
            User admin = User.builder()
                    .loginId("admin")
                    .passwd(passwordEncoder.encode("admin"))
                    .userNm("관리자")
                    .roleCd("ROLE_ADMIN")
                    .useAt("Y")
                    .delAt("N")
                    .rgsUserId("SYSTEM")
                    .build();
            userRepository.save(admin);
        }
    }
}
