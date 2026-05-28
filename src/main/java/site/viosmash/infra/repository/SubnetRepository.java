package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import site.viosmash.infra.dto.response.SubnetResponse;
import site.viosmash.infra.entity.Subnet;

import java.util.Optional;

public interface SubnetRepository extends JpaRepository<Subnet, String> {

    @Query("""
        SELECT new site.viosmash.infra.dto.response.SubnetResponse(
            s.id, s.name, s.networkId, s.cidr, s.gatewayIp, s.dnsNameServers, s.startIp, s.endIp, s.vlanId
        )
        FROM Subnet s
        WHERE (LOWER(s.name) LIKE :keyword
                   OR LOWER(s.cidr) LIKE :keyword)
              AND (:networkId IS NULL OR s.networkId = :networkId)
    """)
    Page<SubnetResponse> findAllByKeyword(String networkId, String keyword, Pageable pageable);


    @Query("""
        SELECT s FROM Subnet s
        WHERE s.networkId = :networkId
            AND (s.vlanId = :vlanId OR s.cidr LIKE CONCAT(:cidr, '%'))
    """)
    Optional<Subnet> findByVlanIdOrLikeCidrAndNetworkId(@Param("vlanId") int vlanId, @Param("cidr") String cidr, @Param("networkId") String networkId);

    @Query("""
        SELECT new site.viosmash.infra.dto.response.SubnetResponse(
            s.id, s.name, s.networkId, s.cidr, s.gatewayIp, s.dnsNameServers, s.startIp, s.endIp, s.vlanId
        )
        FROM Subnet s
        WHERE s.id = :id
    """)
    SubnetResponse findOneById(String id);
}