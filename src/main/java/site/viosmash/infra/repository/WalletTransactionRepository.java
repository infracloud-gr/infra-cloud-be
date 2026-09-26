package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.entity.WalletTransaction;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, String> {

    Page<WalletTransaction> findAllByUserIdOrderByCreatedAtDesc(String userId, Pageable pageable);

    List<WalletTransaction> findAllByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            String userId, LocalDateTime start, LocalDateTime end
    );

    Optional<WalletTransaction> findByReferenceId(String referenceId);

    @Query("""
        SELECT SUM(wt.amount)
        FROM WalletTransaction wt
        WHERE wt.userId = :userId
            AND wt.type = :type
    """)
    long getTotalAmountByUserIdAndType(String userId, int type);
}
