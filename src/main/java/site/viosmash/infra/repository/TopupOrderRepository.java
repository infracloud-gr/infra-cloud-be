package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import site.viosmash.infra.entity.TopupOrder;

import java.util.List;
import java.util.Optional;

public interface TopupOrderRepository extends JpaRepository<TopupOrder, String> {

    Optional<TopupOrder> findByOrderCode(Long orderCode);

    Optional<TopupOrder> findByOrderCodeAndUserId(Long orderCode, String userId);

    Page<TopupOrder> findAllByUserIdOrderByCreatedAtDesc(String userId, Pageable pageable);

    List<TopupOrder> findAllByUserIdAndOrderStatus(String userId, String orderStatus);
}
