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

    @Query("SELECT wt FROM WalletTransaction wt WHERE wt.userId = :userId " +
           "AND (:type IS NULL OR wt.type = :type) " +
           "AND (:keyword IS NULL OR :keyword = '' OR LOWER(wt.referenceId) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(wt.description) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "ORDER BY wt.createdAt DESC")
    Page<WalletTransaction> searchTransactions(String userId, Integer type, String keyword, Pageable pageable);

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
    Long getTotalAmountByUserIdAndType(String userId, int type);
}
