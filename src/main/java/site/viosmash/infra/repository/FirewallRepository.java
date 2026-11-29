package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.dto.response.FirewallResponse;
import site.viosmash.infra.entity.Firewall;

import java.util.List;

public interface FirewallRepository extends JpaRepository<Firewall, String> {

    @Query("""
         SELECT new site.viosmash.infra.dto.response.FirewallResponse(
            f.id, f.name, f.createdAt, f.description
         )
         FROM Firewall f
         WHERE (LOWER(f.name) LIKE :keyword
                OR LOWER(f.description) LIKE :keyword)
             AND (:userId IS NULL OR f.createdUser = :userId)
    """)
    Page<FirewallResponse> findAllByKeyword(Pageable pageable, String keyword, String userId);

    @Query("""
         SELECT new site.viosmash.infra.dto.response.FirewallResponse(
            f.id, f.name, f.createdAt, f.description
         )
         FROM Firewall f
         WHERE f.id = :firewallId
    """)
    FirewallResponse findOneById(String firewallId);

    List<Firewall> findAllByStatus(int status);
}