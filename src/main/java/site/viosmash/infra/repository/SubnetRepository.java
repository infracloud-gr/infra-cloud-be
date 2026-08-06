package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import site.viosmash.infra.dto.response.SubnetResponse;
import site.viosmash.infra.entity.Subnet;

import java.util.List;
import java.util.Optional;

public interface SubnetRepository extends JpaRepository<Subnet, String> {

    @Query("""
        SELECT new site.viosmash.infra.dto.response.SubnetResponse(
            s.id, s.name, s.networkId, s.cidr, s.gatewayIp, s.dnsNameServers, s.startIp, s.endIp
        )
        FROM Subnet s
        WHERE (LOWER(s.name) LIKE :keyword
                   OR LOWER(s.cidr) LIKE :keyword)
              AND (:networkId IS NULL OR s.networkId = :networkId)
    """)
    Page<SubnetResponse> findAllByKeyword(String networkId, String keyword, Pageable pageable);


    List<Subnet> findByNetworkId(String networkId);

    @Query("""
        SELECT new site.viosmash.infra.dto.response.SubnetResponse(
            s.id, s.name, s.networkId, s.cidr, s.gatewayIp, s.dnsNameServers,
            s.startIp, s.endIp, CONCAT('ovs-', n.code)
        )
        FROM Subnet s
            JOIN Network n ON s.networkId = n.id
        WHERE s.id = :id
    """)
    SubnetResponse findOneById(String id);
}