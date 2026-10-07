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
import com.expenseTracker.user.repository.UserConsentRepository;
import com.expenseTracker.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 내 정보 조회 — 역할명 변환, 유형별 최신 동의 상태, 탈퇴 사용자 차단 */
class UserServiceMyInfoTest {

    private UserRepository userRepo;
    private UserConsentRepository consentRepo;
    private CodeRepository codeRepo;
    private UserService service;

    @BeforeEach
    void setUp() {
        userRepo = mock(UserRepository.class);
        consentRepo = mock(UserConsentRepository.class);
        codeRepo = mock(CodeRepository.class);
        service = new UserService(userRepo, consentRepo, mock(PasswordEncoder.class), codeRepo);
        when(consentRepo.findTopByUserIdAndConsentTypeOrderByAgreedAtDesc(anyString(), any())).thenReturn(Optional.empty());
    }

    private User user() {
        User u = User.builder().userId("u1").loginId("tester").passwd("secret").userNm("홍길동")
                .email("a@b.com").roleCd("ROLE_USER").useAt("Y").delAt("N").build();
        u.setRgsDt(LocalDateTime.of(2026, 1, 2, 3, 4));
        return u;
    }

    @Test
    void 역할명은_공통코드에서_가져오고_동의는_유형별_최신값이다() {
        when(userRepo.findByLoginIdAndDelAt("tester", "N")).thenReturn(Optional.of(user()));
        when(codeRepo.findById(CodeId.builder().groupId("ROLE").codeId("ROLE_USER").build()))
                .thenReturn(Optional.of(Code.builder().codeNm("사용자").build()));
        OffsetDateTime at = OffsetDateTime.now();
        when(consentRepo.findTopByUserIdAndConsentTypeOrderByAgreedAtDesc("u1", ConsentType.TERMS))
                .thenReturn(Optional.of(UserConsent.builder().agreed("Y").agreedAt(at).build()));
        when(consentRepo.findTopByUserIdAndConsentTypeOrderByAgreedAtDesc(eq("u1"), eq(ConsentType.PRIVACY)))
                .thenReturn(Optional.of(UserConsent.builder().agreed("N").agreedAt(at).build()));

        MyInfoResponse info = service.findMyInfo("tester");

        assertThat(info.loginId()).isEqualTo("tester");
        assertThat(info.userNm()).isEqualTo("홍길동");
        assertThat(info.nickname()).isNull();
        assertThat(info.email()).isEqualTo("a@b.com");
        assertThat(info.roleNm()).isEqualTo("사용자");
        assertThat(info.joinedAt()).isEqualTo(LocalDateTime.of(2026, 1, 2, 3, 4));
        assertThat(info.consents()).extracting(MyConsentResponse::consentType)
                .containsExactly(ConsentType.TERMS, ConsentType.PRIVACY, ConsentType.MARKETING);
        assertThat(info.consents()).extracting(MyConsentResponse::agreed).containsExactly(true, false, null);
        assertThat(info.consents().get(0).consentNm()).isEqualTo("이용약관");
    }

    @Test
    void 역할코드가_없으면_코드값을_그대로_쓴다() {
        when(userRepo.findByLoginIdAndDelAt("tester", "N")).thenReturn(Optional.of(user()));
        when(codeRepo.findById(any())).thenReturn(Optional.empty());

        assertThat(service.findMyInfo("tester").roleNm()).isEqualTo("ROLE_USER");
    }

    @Test
    void 삭제된_사용자는_조회할_수_없다() {
        when(userRepo.findByLoginIdAndDelAt("tester", "N")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findMyInfo("tester"))
                .isInstanceOf(BusinessException.class)
                .hasMessage("사용자 정보를 찾을 수 없습니다.");
    }
}
