package com.expenseTracker.expense.entity;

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
@Comment("지출")
@Table(name = "TB_EX_EXPENSE", indexes = {
    @Index(name = "ix_tb_ex_expense_user_id_last_charge_dt", columnList = "USER_ID, LAST_CHARGE_DT")
})
public class Expense extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "EXPENSE_ID")
    @Comment("지출ID")
    private Long expenseId;

    // 업무 데이터 사용자 분리 — 조회·수정·삭제에 USER_ID 조건이 자동으로 붙는다 (UserIdTenantResolver)
    @TenantId
    @Column(name = "USER_ID", length = 36, nullable = false)
    @Comment("사용자ID")
    private String userId;

    @Column(name = "ACCOUNT_ID")
    @Comment("결제수단ID")
    private Long accountId;

    @Column(name = "CATEGORY_CD", length = 30, nullable = false)
    @Comment("카테고리코드")
    private String categoryCd;

    @Column(name = "EXPENSE_DT", nullable = false)
    @Comment("지출일자")
    private LocalDate expenseDt;

    @Column(name = "AMOUNT", precision = 15, scale = 2, nullable = false)
    @Comment("총 결제금액")
    private BigDecimal amount;

    @Column(name = "INSTALLMENT_MONTHS", nullable = false)
    @Comment("할부개월수")
    private Integer installmentMonths;

    @Column(name = "LAST_CHARGE_DT", nullable = false)
    @Comment("마지막 회차 청구일")
    private LocalDate lastChargeDt;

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
