package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import site.viosmash.infra.dto.response.StatisticCount;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.VirtualMachine;

import java.util.List;
import java.util.Optional;

public interface VirtualMachineRepository extends JpaRepository<VirtualMachine, String> {

    @Query("""
        SELECT new site.viosmash.infra.dto.response.VirtualMachineResponse(
            vm.id,
            vm.name,
            vm.ip,
            vm.status,
            vm.createdAt
        )
        FROM VirtualMachine vm
        WHERE LOWER(vm.name) LIKE :keyword
            AND (:userId IS NULL OR vm.createdUser = :userId)
            AND (:status IS NULL OR vm.status = :status)
        ORDER BY vm.createdAt
    """)
    Page<VirtualMachineResponse> findAllByKeyword(Pageable pageable, String keyword, Integer status, String userId);

    Optional<VirtualMachine> findByIdAndStatus(String id, int status);

    @Query("""
        SELECT new site.viosmash.infra.dto.response.VirtualMachineResponse(
            vm.id,
            vm.name,
            vm.ram,
            vm.vcpu,
            vm.rootDisk,
            vm.volumeId,
            vm.subnetId,
            vm.ip,
            vm.status,
            vm.password,
            vm.createdAt,
            new site.viosmash.infra.dto.response.ServerResponse(
                cs.id,
                cs.ip,
                cs.name,
                cs.username,
                cs.password,
                cs.ram,
                cs.cpu,
                cs.rootDisk,
                cs.usedRam,
                cs.usedCpu,
                cs.usedDisk,
                cs.status,
                cs.sshPort,
                cs.macAddress,
                cs.privateDomain,
                cs.publicDomain
            )
        )
        FROM VirtualMachine vm
          JOIN Server cs ON vm.serverId = cs.id
        WHERE vm.id = :vmId
    """)
    Optional<VirtualMachineResponse> findOneById(@Param("vmId") String vmId);

    @Query("""
        SELECT new site.viosmash.infra.dto.response.VirtualMachineResponse(
            vm.id, vm.subnetId, vm.ip, vm.sshPrivateKey, vm.password,
            new site.viosmash.infra.dto.response.ServerResponse(
                cs.id, cs.ip, cs.name, cs.username, cs.password, cs.ram, cs.cpu,
                cs.rootDisk, cs.usedRam, cs.usedCpu, cs.usedDisk, cs.status,
                cs.sshPort, cs.macAddress, cs.privateDomain, cs.publicDomain
            )
        )
        FROM VirtualMachine vm
          JOIN Server cs ON vm.serverId = cs.id
        WHERE (:vmStatus IS NULL OR vm.status = :vmStatus)
            AND (:serverStatus IS NULL OR cs.status = :serverStatus)
    """)
    List<VirtualMachineResponse> findAllByKeyword(Integer vmStatus, Integer serverStatus);

    @Query(value = """
        SELECT
            COUNT(vm.id),
            SUM(CASE WHEN vm.status = 1 THEN 1 ELSE 0 END),
            SUM(CASE WHEN vm.status = 0 THEN 1 ELSE 0 END),
            SUM(CASE WHEN vm.status = -2 THEN 1 ELSE 0 END)
        FROM virtual_machine vm
    """, nativeQuery = true)
    StatisticCount countVm();


    @Query(value = """
        SELECT
            MONTH(vm.created_at) AS month,
            COUNT(vm.id), 1
        FROM virtual_machine vm
        WHERE YEAR(vm.created_at) = :year
        GROUP BY month
    """, nativeQuery = true)
    List<StatisticCount> countByYear(Integer year);
}