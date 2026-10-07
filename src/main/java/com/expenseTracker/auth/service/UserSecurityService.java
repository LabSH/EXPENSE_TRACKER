package com.expenseTracker.auth.service;

import com.expenseTracker.auth.security.LoginUser;
import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserSecurityService implements UserDetailsService {

    private final UserRepository userRepository;

    /** Spring Security 인증 시 호출, 로그인ID로 사용자 로드 */
    @Override
    public UserDetails loadUserByUsername(String loginId) throws UsernameNotFoundException {
        User user = userRepository.findByLoginIdAndDelAt(loginId, "N")
                .orElseThrow(() -> new UsernameNotFoundException("사용자를 찾을 수 없습니다: " + loginId));

        // USER_ID 를 principal 에 담아 업무 데이터 조회의 사용자 조건(tenant)으로 쓴다
        // 관리자가 비활성(USE_AT=N)으로 바꾼 계정은 로그인할 수 없다 (DisabledException → 로그인 실패)
        return new LoginUser(user.getUserId(), user.getLoginId(), user.getPasswd(),
                "Y".equals(user.getUseAt()),
                List.of(new SimpleGrantedAuthority(user.getRoleCd())));
    }
}
