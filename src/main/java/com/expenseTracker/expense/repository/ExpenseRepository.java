package com.expenseTracker.expense.repository;

import com.expenseTracker.expense.entity.Expense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {
    /**
     * 청구 기간[expenseDt, lastChargeDt]이 [from, to]와 겹치는 지출을 keyword/accountId/categoryCd 조건으로 검색 (빈 값 조건은 무시).
     * 정렬 기준인 청구일은 회차를 펼친 뒤에야 정해지므로 정렬은 Service에서 한다.
     */
    @Query("""
            SELECT M1 FROM Expense M1
            WHERE M1.userId = :userId AND M1.delAt = :delAt
            AND M1.expenseDt <= :to AND M1.lastChargeDt >= :from
            AND (:keyword = '' OR LOWER(M1.merchantNm) LIKE LOWER(CONCAT('%', :keyword, '%')))
            AND (:accountId IS NULL OR M1.accountId = :accountId)
            AND (:categoryCd = '' OR M1.categoryCd = :categoryCd)
            """)
    List<Expense> searchCharging(@Param("userId") String userId, @Param("delAt") String delAt,
                                 @Param("from") LocalDate from, @Param("to") LocalDate to,
                                 @Param("keyword") String keyword, @Param("accountId") Long accountId,
                                 @Param("categoryCd") String categoryCd);

    /** 해당 계좌를 참조하는(삭제되지 않은) 지출 건수 */
    long countByAccountIdAndDelAt(Long accountId, String delAt);

    /** 승인번호로 삭제되지 않은 지출 조회 — 카드 이용내역 업로드 중복 판정용 (파일의 승인번호를 한 번에 조회) */
    List<Expense> findByUserIdAndDelAtAndApprovalNoIn(String userId, String delAt, Collection<String> approvalNos);
}
