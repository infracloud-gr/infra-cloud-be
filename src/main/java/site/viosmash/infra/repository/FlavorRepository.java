package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.dto.response.FlavorResponse;
import site.viosmash.infra.entity.Flavor;

import java.util.Optional;

public interface FlavorRepository extends JpaRepository<Flavor, String> {

    Optional<Flavor> findByRamAndVcpuAndRootDisk(int ram, int cpu, int disk);

    @Query("""
        SELECT new site.viosmash.infra.dto.response.FlavorResponse(
            f.id, f.createdAt, f.name, f.vcpu, f.ram, f.rootDisk
        )
        FROM Flavor f
        WHERE LOWER(f.name) LIKE :keyword
    """)
    Page<FlavorResponse> findAllByKeyword(Pageable pageable, String keyword);

    @Query("""
        SELECT new site.viosmash.controller.flavor.vo.FlavorRespVO(
            f.id,
            f.createdAt,
            f.name,
            f.vcpu,
            f.ram,
            f.rootDisk
        )
        FROM Flavor f
        WHERE f.id = :id
    """)
    FlavorResponse findOneById(String id);
}