package com.expenseTracker.account.repository;

import com.expenseTracker.account.entity.Account;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
    /** 사용자의 삭제되지 않은 계좌를 사용 중 먼저('Y' > 'N'), 그다음 등록일 역순으로 조회 */
    List<Account> findByUserIdAndDelAtOrderByUseAtDescRgsDtDesc(String userId, String delAt);

    /** 사용자 소유이면서 삭제되지 않은 계좌 조회 (유형·사용여부 판정은 서비스에서) */
    Optional<Account> findByAccountIdAndUserIdAndDelAt(Long accountId, String userId, String delAt);
}
