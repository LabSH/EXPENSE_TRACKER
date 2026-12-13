package com.expenseTracker.common.init;

import com.expenseTracker.code.entity.Code;
import com.expenseTracker.code.entity.CodeGroup;
import com.expenseTracker.code.entity.CodeId;
import com.expenseTracker.code.repository.CodeGroupRepository;
import com.expenseTracker.code.repository.CodeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 앱 시작 시 화면·로직이 의존하는 공통코드가 DB에 없으면 자동으로 넣는다 (관리자 계정 초기화와 같은 방식).
 *
 * 규칙
 *  - 그룹·코드 단위로 '없는 것만' 추가한다. 이미 있는 코드의 이름·순서·사용여부는 건드리지 않는다 (관리 화면 수정값 유지).
 *  - 새 버전에서 코드를 추가하면(예: 지출 카테고리) 기존 DB에도 다음 시작 때 반영된다.
 *  - 관리 화면에서 '삭제'한 코드도 다음 시작 때 다시 생긴다. 코드에서 상수로 참조하는 시스템 코드라서다.
 *    화면에서 숨기려면 삭제 대신 사용여부를 N 으로 바꾼다.
 *
 * 값의 원본은 DATABASE/DML/TB_CO_CODE_*.sql 과 같다. 코드를 추가·변경할 때는 두 곳을 함께 고친다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DefaultCodeInitializer implements ApplicationRunner {

    private static final String SYSTEM_USER = "SYSTEM";

    private record Seed(String codeId, String codeNm, int sortSn) {}

    private record GroupSeed(String groupId, String groupNm, List<Seed> codes) {}

    private static final List<GroupSeed> SEEDS = List.of(
            new GroupSeed("ROLE", "사용자 역할", List.of(
                    new Seed("ROLE_ADMIN", "관리자", 1),
                    new Seed("ROLE_USER", "사용자", 2),
                    new Seed("ROLE_VIEWER", "뷰어", 3))),
            new GroupSeed("LOGLEVEL", "로그레벨", List.of(
                    new Seed("LOGLEVEL_001", "INFO", 1),
                    new Seed("LOGLEVEL_002", "DEBUG", 2),
                    new Seed("LOGLEVEL_003", "ERROR", 3),
                    new Seed("LOGLEVEL_004", "WARNING", 4))),
            new GroupSeed("ACCOUNTTYPE", "계좌유형", List.of(
                    new Seed("ACCOUNTTYPE_001", "카드", 1),
                    new Seed("ACCOUNTTYPE_002", "계좌", 2),
                    new Seed("ACCOUNTTYPE_003", "현금", 3))),
            new GroupSeed("EXPENSECYCLE", "지출주기", List.of(
                    new Seed("EXPENSECYCLE_001", "매일", 1),
                    new Seed("EXPENSECYCLE_002", "매주", 2),
                    new Seed("EXPENSECYCLE_003", "격주", 3),
                    new Seed("EXPENSECYCLE_004", "매월", 4),
                    new Seed("EXPENSECYCLE_005", "격월", 5),
                    new Seed("EXPENSECYCLE_006", "분기", 6),
                    new Seed("EXPENSECYCLE_007", "반기", 7),
                    new Seed("EXPENSECYCLE_008", "매년", 8))),
            // 고정지출용(001~005) + 지출용(007~013). '기타'는 항상 마지막(99)
            new GroupSeed("CATEGORY", "분류", List.of(
                    new Seed("CATEGORY_001", "주거비", 1),
                    new Seed("CATEGORY_002", "통신비", 2),
                    new Seed("CATEGORY_003", "구독료", 3),
                    new Seed("CATEGORY_004", "보험료", 4),
                    new Seed("CATEGORY_005", "대출/이자", 5),
                    new Seed("CATEGORY_007", "식비", 6),
                    new Seed("CATEGORY_008", "카페·간식", 7),
                    new Seed("CATEGORY_009", "교통", 8),
                    new Seed("CATEGORY_010", "쇼핑", 9),
                    new Seed("CATEGORY_011", "생활", 10),
                    new Seed("CATEGORY_012", "의료", 11),
                    new Seed("CATEGORY_013", "문화·여가", 12),
                    new Seed("CATEGORY_006", "기타", 99))),
            new GroupSeed("INCOMETYPE", "소득종류", List.of(
                    new Seed("INCOMETYPE_001", "급여", 1),
                    new Seed("INCOMETYPE_002", "상여", 2),
                    new Seed("INCOMETYPE_003", "부수입", 3),
                    new Seed("INCOMETYPE_004", "금융소득", 4),
                    new Seed("INCOMETYPE_005", "기타", 5))),
            // 계좌·카드 발급기관 (1금융권 은행만). 은행계 카드는 은행 코드를 같이 쓴다 (신한카드 → 신한)
            new GroupSeed("ISSUER", "발급기관", List.of(
                    new Seed("ISSUER_001", "KB국민", 1),
                    new Seed("ISSUER_002", "신한", 2),
                    new Seed("ISSUER_003", "하나", 3),
                    new Seed("ISSUER_004", "우리", 4),
                    new Seed("ISSUER_005", "NH농협", 5),
                    new Seed("ISSUER_006", "IBK기업", 6),
                    new Seed("ISSUER_007", "카카오뱅크", 7),
                    new Seed("ISSUER_008", "토스뱅크", 8),
                    new Seed("ISSUER_009", "케이뱅크", 9),
                    new Seed("ISSUER_010", "SC제일", 10),
                    new Seed("ISSUER_011", "iM뱅크", 11),
                    new Seed("ISSUER_012", "부산", 12),
                    new Seed("ISSUER_013", "경남", 13),
                    new Seed("ISSUER_014", "광주", 14),
                    new Seed("ISSUER_015", "전북", 15),
                    new Seed("ISSUER_016", "제주", 16),
                    new Seed("ISSUER_017", "Sh수협", 17),
                    new Seed("ISSUER_018", "KDB산업", 18),
                    new Seed("ISSUER_019", "씨티", 19))),
            // 지출상태 — 카드 업로드 '승인' 건은 001(승인내역 메뉴, 지출 합계 제외), 결제확정·수동 등록은 002. ExpenseService 상수가 참조한다
            new GroupSeed("EXPENSESTATUS", "지출상태", List.of(
                    new Seed("EXPENSESTATUS_001", "승인", 1),
                    new Seed("EXPENSESTATUS_002", "결제확정", 2)))
    );

    private final CodeGroupRepository codeGroupRepository;
    private final CodeRepository codeRepository;

    /** 없는 공통코드 그룹·코드만 추가한다 */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        int added = 0;
        for (GroupSeed g : SEEDS) {
            CodeGroup group = codeGroupRepository.findById(g.groupId()).orElseGet(() -> codeGroupRepository.save(
                    CodeGroup.builder().groupId(g.groupId()).groupNm(g.groupNm()).rgsUserId(SYSTEM_USER).build()));

            for (Seed s : g.codes()) {
                CodeId id = new CodeId(s.codeId(), g.groupId());
                if (codeRepository.existsById(id)) continue;
                codeRepository.save(Code.builder()
                        .id(id)
                        .codeGroup(group)
                        .codeNm(s.codeNm())
                        .sortSn(s.sortSn())
                        .useAt("Y")
                        .rgsUserId(SYSTEM_USER)
                        .build());
                added++;
            }
        }
        if (added > 0) log.info("기본 공통코드 {}건을 추가했습니다.", added);
    }
}
