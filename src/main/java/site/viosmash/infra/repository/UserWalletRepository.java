package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import site.viosmash.infra.entity.UserWallet;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface UserWalletRepository extends JpaRepository<UserWallet, String> {

    Optional<UserWallet> findByUserId(String userId);

    Page<UserWallet> findAllByWalletStatus(Pageable pageable, String walletStatus);

    @Query("SELECT w FROM UserWallet w WHERE w.walletStatus = :status AND w.modifiedAt <= :threshold")
    List<UserWallet> findAbandonedWallets(@Param("status") String status, @Param("threshold") LocalDateTime threshold);

    boolean existsByUserId(String userId);
}
