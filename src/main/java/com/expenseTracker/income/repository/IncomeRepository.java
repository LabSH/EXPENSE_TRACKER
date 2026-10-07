package com.expenseTracker.income.repository;

import com.expenseTracker.income.entity.Income;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface IncomeRepository extends JpaRepository<Income, Long> {
    /** 기간[from, to] 안에서 keyword/accountId/incomeTypeCd 조건으로 검색 (빈 값 조건은 무시) */
    @Query("""
            SELECT M1 FROM Income M1
            WHERE M1.userId = :userId AND M1.delAt = :delAt
            AND M1.incomeDt BETWEEN :from AND :to
            AND (:keyword = '' OR LOWER(M1.content) LIKE LOWER(CONCAT('%', :keyword, '%')))
            AND (:accountId IS NULL OR M1.accountId = :accountId)
            AND (:incomeTypeCd = '' OR M1.incomeTypeCd = :incomeTypeCd)
            ORDER BY M1.incomeDt DESC, M1.incomeId DESC
            """)
    List<Income> search(@Param("userId") String userId, @Param("delAt") String delAt,
                        @Param("from") LocalDate from, @Param("to") LocalDate to,
                        @Param("keyword") String keyword, @Param("accountId") Long accountId,
                        @Param("incomeTypeCd") String incomeTypeCd);

    /** 기간[from, to] 수입 합계 (없으면 0) */
    @Query("""
            SELECT COALESCE(SUM(M1.amount), 0) FROM Income M1
            WHERE M1.userId = :userId AND M1.delAt = :delAt
            AND M1.incomeDt BETWEEN :from AND :to
            """)
    BigDecimal sumAmountBetween(@Param("userId") String userId, @Param("delAt") String delAt,
                                @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** 해당 계좌를 참조하는(삭제되지 않은) 수입 건수 */
    long countByAccountIdAndDelAt(Long accountId, String delAt);
}
