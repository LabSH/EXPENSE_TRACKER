package com.expenseTracker.income.entity;

import com.expenseTracker.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Comment;
import org.hibernate.annotations.TenantId;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Comment("수입")
@Table(name = "TB_INCOME", indexes = {
    @Index(name = "ix_tb_income_user_id_income_dt", columnList = "USER_ID, INCOME_DT")
})
public class Income extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "INCOME_ID")
    @Comment("수입ID")
    private Long incomeId;

    // 업무 데이터 사용자 분리 — 조회·수정·삭제에 USER_ID 조건이 자동으로 붙는다 (UserIdTenantResolver)
    @TenantId
    @Column(name = "USER_ID", length = 36, nullable = false)
    @Comment("사용자ID")
    private String userId;

    @Column(name = "ACCOUNT_ID")
    @Comment("입금계좌ID")
    private Long accountId;

    @Column(name = "INCOME_TYPE_CD", length = 30, nullable = false)
    @Comment("소득종류코드")
    private String incomeTypeCd;

    @Column(name = "INCOME_DT", nullable = false)
    @Comment("소득일자")
    private LocalDate incomeDt;

    @Column(name = "AMOUNT", precision = 15, scale = 2, nullable = false)
    @Comment("금액")
    private BigDecimal amount;

    @Column(name = "CONTENT", length = 200)
    @Comment("내용")
    private String content;

    @Column(name = "MEMO", length = 500)
    @Comment("메모")
    private String memo;

    @Column(name = "FILE_GROUP_ID", length = 36)
    @Comment("첨부파일그룹ID")
    private String fileGroupId;

    @Column(name = "USE_AT", length = 1)
    @Comment("사용여부")
    private String useAt;

    @Column(name = "DEL_AT", length = 1)
    @Comment("삭제여부")
    private String delAt;
}
