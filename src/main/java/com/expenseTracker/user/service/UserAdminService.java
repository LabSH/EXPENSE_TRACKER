package com.expenseTracker.user.service;

import com.expenseTracker.code.entity.CodeId;
import com.expenseTracker.code.repository.CodeRepository;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.user.dto.UserResponse;
import com.expenseTracker.user.dto.UserStats;
import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserAdminService {

    private static final int MAX_RESULTS = 100;
    // 권한 코드는 공통코드 ROLE 그룹에 있는 값만 허용한다 (임의 문자열이 그대로 GrantedAuthority 가 되지 않도록)
    private static final String ROLE_GROUP_ID = "ROLE";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final CodeRepository codeRepository;

    /** 삭제되지 않은 사용자 전체 목록을 등록일 역순으로 조회 */
    @Transactional(readOnly = true)
    public List<UserResponse> findAllUsers() {
        Pageable limit = PageRequest.of(0, MAX_RESULTS);
        return userRepository.findByDelAtOrderByRgsDtDesc("N", limit)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /** 이름 키워드로 사용자 검색 */
    @Transactional(readOnly = true)
    public List<UserResponse> searchUsers(String keyword) {
        Pageable limit = PageRequest.of(0, MAX_RESULTS);
        return userRepository.findByDelAtAndUserNmContainingIgnoreCaseOrderByRgsDtDesc("N", keyword, limit)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /** 전체/활성/비활성 사용자 통계 집계 */
    @Transactional(readOnly = true)
    public UserStats getStats() {
        long total = userRepository.countByDelAt("N");
        long active = userRepository.countByDelAtAndUseAt("N", "Y");
        return new UserStats(total, active, total - active);
    }

    /** 관리자가 신규 사용자를 등록. 로그인ID 중복이면 예외 발생 */
    @Transactional
    public UserResponse addUser(String loginId, String passwd, String userNm, String email, String roleCd, String adminId) {
        // 삭제된 사용자의 ID 도 재사용할 수 없다 (LOGIN_ID 유니크 제약, 첨부파일 소유자가 loginId 기준)
        if (userRepository.existsByLoginId(loginId)) {
            throw new BusinessException("이미 사용 중인 아이디입니다.");
        }
        validateRoleCd(roleCd);
        User user = User.builder()
                .loginId(loginId)
                .passwd(passwordEncoder.encode(passwd))
                .userNm(userNm)
                .email(email == null || email.isBlank() ? null : email)
                .roleCd(roleCd)
                .useAt("Y")
                .delAt("N")
                .rgsUserId(adminId)
                .build();
        userRepository.save(user);
        return toResponse(user);
    }

    /** 사용자 활성/비활성 상태를 토글 */
    @Transactional
    public UserResponse updateStatus(String userId, String adminId) {
        User user = findActiveUser(userId);
        validateNotSelf(user, adminId, "본인 계정은 비활성으로 바꿀 수 없습니다.");
        user.setUseAt("Y".equals(user.getUseAt()) ? "N" : "Y");
        user.setUpdUserId(adminId);
        return toResponse(user);
    }

    /** 사용자 권한 변경 */
    @Transactional
    public UserResponse updateRole(String userId, String roleCd, String adminId) {
        User user = findActiveUser(userId);
        validateNotSelf(user, adminId, "본인 계정의 권한은 바꿀 수 없습니다.");
        validateRoleCd(roleCd);
        user.setRoleCd(roleCd);
        user.setUpdUserId(adminId);
        return toResponse(user);
    }

    /** 사용자 비밀번호를 로그인ID 기반 값으로 초기화 */
    @Transactional
    public void updatePasswordToDefault(String userId, String adminId) {
        User user = findActiveUser(userId);
        user.setPasswd(passwordEncoder.encode(user.getLoginId()));
        user.setUpdUserId(adminId);
    }

    /** 사용자 논리 삭제 */
    @Transactional
    public void deleteUser(String userId, String adminId) {
        User user = findActiveUser(userId);
        validateNotSelf(user, adminId, "본인 계정은 삭제할 수 없습니다.");
        user.setDelAt("Y");
        user.setUpdUserId(adminId);
    }

    /** 공통코드 ROLE 그룹에 있는 권한 코드인지 확인 */
    private void validateRoleCd(String roleCd) {
        if (!codeRepository.existsById(CodeId.builder().groupId(ROLE_GROUP_ID).codeId(roleCd).build())) {
            throw new BusinessException("존재하지 않는 권한입니다.");
        }
    }

    /**
     * 관리자가 자기 자신을 강등·비활성·삭제하지 못하게 막는다.
     * 마지막 관리자가 스스로 권한을 잃으면 관리 화면에 들어올 사람이 없어진다. adminId 는 로그인ID.
     */
    private void validateNotSelf(User target, String adminId, String message) {
        if (target.getLoginId().equals(adminId)) {
            throw new BusinessException(message);
        }
    }

    /** 삭제되지 않은 사용자를 ID로 조회, 없으면 예외 발생 */
    private User findActiveUser(String userId) {
        return userRepository.findById(userId)
                .filter(u -> "N".equals(u.getDelAt()))
                .orElseThrow(() -> new BusinessException("사용자를 찾을 수 없습니다."));
    }

    /** User 엔티티를 응답 DTO로 변환 */
    private UserResponse toResponse(User u) {
        return new UserResponse(u.getUserId(), u.getLoginId(), u.getUserNm(), u.getEmail(), u.getRoleCd(), u.getUseAt());
    }
}
