package com.expenseTracker.user.service;

import com.expenseTracker.code.entity.Code;
import com.expenseTracker.code.entity.CodeId;
import com.expenseTracker.code.repository.CodeRepository;
import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.user.dto.MyConsentResponse;
import com.expenseTracker.user.dto.MyInfoResponse;
import com.expenseTracker.user.entity.ConsentType;
import com.expenseTracker.user.entity.User;
import com.expenseTracker.user.entity.UserConsent;
import com.expenseTracker.user.model.UserJoinForm;
import com.expenseTracker.user.repository.UserConsentRepository;
import com.expenseTracker.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final UserConsentRepository userConsentRepository;
    private final PasswordEncoder passwordEncoder;
    private final CodeRepository codeRepository;

    private static final String ROLE_GROUP_ID = "ROLE";

    /** 로그인ID 중복 여부 확인 — 삭제된 사용자의 ID 도 재사용할 수 없다 (LOGIN_ID 유니크 제약, 첨부파일 소유자가 loginId 기준) */
    @Transactional(readOnly = true)
    public boolean isLoginIdDuplicate(String loginId) {
        return userRepository.existsByLoginId(loginId);
    }

    /** 회원가입 처리 — 비밀번호 암호화 후 저장하고 동의이력 기록 */
    @Transactional
    public void join(UserJoinForm form) {
        if (isLoginIdDuplicate(form.getLoginId())) {
            throw new BusinessException("이미 사용 중인 아이디입니다.");
        }

        User user = User.builder()
                .loginId(form.getLoginId())
                .passwd(passwordEncoder.encode(form.getPasswd()))
                .userNm(form.getUserNm())
                .nickname(form.getNickname() == null || form.getNickname().isBlank() ? null : form.getNickname())
                .email(form.getEmail() == null || form.getEmail().isBlank() ? null : form.getEmail())
                .roleCd("ROLE_USER")
                .useAt("Y")
                .delAt("N")
                .rgsUserId(form.getLoginId())
                .build();
        userRepository.save(user);

        OffsetDateTime agreedAt = OffsetDateTime.now();
        List<UserConsent> consents = List.of(
                buildConsent(user.getUserId(), ConsentType.TERMS, "Y", agreedAt),
                buildConsent(user.getUserId(), ConsentType.PRIVACY, "Y", agreedAt),
                buildConsent(user.getUserId(), ConsentType.MARKETING, form.isMarketingAgreed() ? "Y" : "N", agreedAt)
        );
        userConsentRepository.saveAll(consents);
    }

    /** 로그인한 사용자 본인 정보 조회 — 역할명은 공통코드, 동의는 유형별 최신 이력 */
    @Transactional(readOnly = true)
    public MyInfoResponse findMyInfo(String loginId) {
        User user = userRepository.findByLoginIdAndDelAt(loginId, "N")
                .orElseThrow(() -> new BusinessException("사용자 정보를 찾을 수 없습니다."));

        String roleNm = codeRepository.findById(CodeId.builder().groupId(ROLE_GROUP_ID).codeId(user.getRoleCd()).build())
                .map(Code::getCodeNm)
                .orElse(user.getRoleCd());

        List<MyConsentResponse> consents = Arrays.stream(ConsentType.values())
                .map(type -> userConsentRepository.findTopByUserIdAndConsentTypeOrderByAgreedAtDesc(user.getUserId(), type)
                        .map(c -> new MyConsentResponse(type, type.getLabel(), "Y".equals(c.getAgreed()), c.getAgreedAt()))
                        .orElseGet(() -> new MyConsentResponse(type, type.getLabel(), null, null)))
                .toList();

        return new MyInfoResponse(user.getLoginId(), user.getUserNm(), user.getNickname(), user.getEmail(),
                roleNm, user.getRgsDt(), consents);
    }

    /** 동의이력 엔티티 생성 */
    private UserConsent buildConsent(String userId, ConsentType type, String agreed, OffsetDateTime agreedAt) {
        return UserConsent.builder()
                .userId(userId)
                .consentType(type)
                .agreed(agreed)
                .agreedAt(agreedAt)
                .build();
    }
}
