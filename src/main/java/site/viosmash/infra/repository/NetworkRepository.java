package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.dto.response.NetworkResponse;
import site.viosmash.infra.entity.Network;

import java.util.Optional;

public interface NetworkRepository extends JpaRepository<Network, String> {

    Optional<Network> findByCode(String code);

    @Query("""
         SELECT new site.viosmash.infra.dto.response.NetworkResponse(
            n.id, n.name, n.createdAt
         )
         FROM Network n
         WHERE LOWER(n.name) LIKE :keyword
            AND (:userId IS NULL OR n.createdUser = :userId)
    """)
    Page<NetworkResponse> findAllByKeyword(Pageable pageable, String keyword, String userId);

    Optional<Network> findByVxlanId(int vxlanId);

    @Query("""
         SELECT new site.viosmash.infra.dto.response.NetworkResponse(
            n.id, n.name, n.createdAt, n.isEnableNat, 1
         )
         FROM Network n
         WHERE n.id = :id
    """)
    NetworkResponse findOneById(String id);
}