package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import site.viosmash.infra.dto.response.RouterResponse;
import site.viosmash.infra.entity.Router;

import javax.swing.text.html.Option;
import java.util.Optional;

public interface RouterRepository extends JpaRepository<Router, String> {

    Optional<Router> findByNetworkId(String code);

    @Query("""
        SELECT r
        FROM Router r
            JOIN Subnet s ON s.networkId = r.networkId
        WHERE s.id = :subnetId
    """)
    Optional<Router> findBySubnetId(String subnetId);

    @Query("""
        SELECT new site.viosmash.infra.dto.response.RouterResponse(
            r.id, r.name, r.type, n.id, n.name, r.createdAt
        )
        FROM Router r JOIN Network n ON r.networkId = n.id
        WHERE LOWER(r.name) LIKE :keyword
            AND (:type IS NULL OR r.type = :type)
            AND (:user IS NULL OR r.createdUser = :user)
    """)
    Page<RouterResponse> findAllByKeyword(Pageable pageable, @Param("keyword") String keyword, @Param("type") Integer type, @Param("user") String user);

    @Query("""
        SELECT new site.viosmash.infra.dto.response.RouterResponse(
            r.id, r.name, r.type, n.id, n.name, r.createdAt
        )
        FROM Router r JOIN Network n ON r.networkId = n.id
        WHERE r.id = :id
    """)
    Optional<RouterResponse> findOneById(String id);
}