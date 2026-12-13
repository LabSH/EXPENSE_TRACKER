package com.expenseTracker.account.entity;

import com.expenseTracker.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Comment;
import org.hibernate.annotations.TenantId;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Comment("계좌·카드")
@Table(name = "TB_CO_ACCOUNT", indexes = {
        @Index(name = "ix_tb_co_account_user_id", columnList = "USER_ID")
})
public class Account extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ACCOUNT_ID")
    @Comment("계좌ID")
    private Long accountId;

    // 업무 데이터 사용자 분리 — 조회·수정·삭제에 USER_ID 조건이 자동으로 붙는다 (UserIdTenantResolver)
    @TenantId
    @Column(name = "USER_ID", length = 36, nullable = false)
    @Comment("사용자ID")
    private String userId;

    @Column(name = "ACCOUNT_TYPE_CD", length = 30)
    @Comment("계좌유형코드")
    private String accountTypeCd;

    @Column(name = "ACCOUNT_NM", length = 50, nullable = false)
    @Comment("계좌명")
    private String accountNm;

    @Column(name = "ISSUER_CD", length = 30)
    @Comment("발급기관코드")
    private String issuerCd;

    // (USER_ID, ISSUER_CD, CARD_MATCH_NO) 중복 방지는 부분 UNIQUE 인덱스라 DDL 에만 있다
    // (DATABASE/DDL/TB_CO_ACCOUNT.sql 의 ux_tb_co_account_card_match). @Index(unique) 로 옮기지 말 것
    @Column(name = "CARD_MATCH_NO", length = 3)
    @Comment("카드식별번호 (카드번호 끝4자리 중 앞3자리)")
    private String cardMatchNo;

    // 카드 이용내역 업로드 미리보기에서 이 카드 행의 카테고리 빈 칸을 채우는 기본값 (카드만, 공통코드 CATEGORY)
    @Column(name = "DEFAULT_CATEGORY_CD", length = 30)
    @Comment("주 사용 카테고리코드")
    private String defaultCategoryCd;

    @Column(name = "MEMO", length = 200)
    @Comment("참고용 메모 (민감정보 입력 금지)")
    private String memo;

    @Column(name = "USE_AT", length = 1)
    @Comment("사용여부")
    private String useAt;

    @Column(name = "DEL_AT", length = 1)
    @Comment("삭제여부")
    private String delAt;
}
