package site.viosmash.infra.repository;

import jakarta.persistence.Column;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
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
            vm.id, vm.code, vm.name, vm.ip, vm.status, vm.createdAt, f.billingType
        )
        FROM VirtualMachine vm
            JOIN Flavor f ON f.id = vm.flavorId
        WHERE LOWER(vm.name) LIKE :keyword
            AND (:userId IS NULL OR vm.createdUser = :userId)
            AND (:status IS NULL OR vm.status = :status)
        ORDER BY vm.createdAt
    """)
    Page<VirtualMachineResponse> findAllByKeyword(Pageable pageable, String keyword, Integer status, String userId);

    @Query("""
        SELECT new site.viosmash.infra.dto.response.VirtualMachineResponse(
            vm.id, vm.code, ci.os, vm.name, vm.ram, vm.vcpu, vm.rootDisk, vm.volumeId,
            vm.subnetId, vm.ip, vm.status, vm.password, vm.createdAt,
            new site.viosmash.infra.dto.response.ServerResponse(
                cs.id, cs.ip, cs.privateIp, cs.name, cs.username, cs.password, cs.ram, cs.cpu, cs.rootDisk, cs.usedRam,
                cs.usedCpu, cs.usedDisk, cs.status,  cs.sshPort, cs.macAddress, cs.privateDomain, cs.publicDomain
            )
        )
        FROM VirtualMachine vm
          JOIN Server cs ON vm.serverId = cs.id
          JOIN CloudImage ci ON ci.id = vm.cloudImageId
          JOIN Subnet s ON s.id = vm.subnetId
        WHERE vm.id = :vmId
    """)
    Optional<VirtualMachineResponse> findOneById(@Param("vmId") String vmId);


    @Query("""
        SELECT new site.viosmash.infra.dto.response.VirtualMachineResponse(
            vm.id, vm.name, vm.ram, vm.vcpu, vm.rootDisk, vm.ip, vm.status, vm.password, vm.createdAt, ci.name
        )
        FROM VirtualMachine vm
          JOIN CloudImage ci ON ci.id = vm.cloudImageId
        WHERE vm.id = :vmId
            AND vm.status = 1
    """)
    Optional<VirtualMachineResponse> findDetailById(@Param("vmId") String vmId);

    @Query("""
        SELECT new site.viosmash.infra.dto.response.VirtualMachineResponse(
            vm.id, vm.code, ci.os, vm.name, vm.ram, vm.vcpu, vm.rootDisk, vm.volumeId,
            vm.subnetId, vm.ip, vm.status, vm.password, vm.createdAt,
            new site.viosmash.infra.dto.response.ServerResponse(
                cs.id, cs.ip, cs.privateIp, cs.name, cs.username, cs.password, cs.ram, cs.cpu, cs.rootDisk, cs.usedRam,
                cs.usedCpu, cs.usedDisk, cs.status,  cs.sshPort, cs.macAddress, cs.privateDomain, cs.publicDomain
            )
        )
        FROM VirtualMachine vm
          JOIN Server cs ON vm.serverId = cs.id
          JOIN CloudImage ci ON ci.id = vm.cloudImageId
          JOIN Subnet s ON s.id = vm.subnetId
        WHERE (:vmStatus IS NULL OR vm.status = :vmStatus)
            AND (:serverStatus IS NULL OR cs.status = :serverStatus)
            AND (:serverId IS NULL OR cs.id = :serverId)
    """)
    List<VirtualMachineResponse> findAllByKeyword(Integer vmStatus, Integer serverStatus, String serverId);

    @Query("""
        SELECT new site.viosmash.infra.dto.response.VirtualMachineResponse(
            vm.id, vm.code, ci.os, vm.name, vm.ram, vm.vcpu, vm.rootDisk, vm.volumeId,
            vm.subnetId, vm.ip, vm.status, vm.password, vm.createdAt,
            new site.viosmash.infra.dto.response.ServerResponse(
                cs.id, cs.ip, cs.privateIp, cs.name, cs.username, cs.password, cs.ram, cs.cpu, cs.rootDisk, cs.usedRam,
                cs.usedCpu, cs.usedDisk, cs.status,  cs.sshPort, cs.macAddress, cs.privateDomain, cs.publicDomain
            )
        )
        FROM VirtualMachine vm
          JOIN Server cs ON vm.serverId = cs.id
          JOIN CloudImage ci ON ci.id = vm.cloudImageId
          JOIN Subnet s ON s.id = vm.subnetId
        WHERE (:vmStatus IS NULL OR vm.status IN (:vmStatus))
            AND (:serverStatus IS NULL OR cs.status = :serverStatus)
            AND (:serverId IS NULL OR cs.id = :serverId)
    """)
    List<VirtualMachineResponse> findAllByKeyword(List<Integer> vmStatus, Integer serverStatus, String serverId);

    @Query(value = """
        SELECT
            COUNT(vm.id),
            SUM(CASE WHEN vm.status = 1 THEN 1 ELSE 0 END),
            SUM(CASE WHEN vm.status = 0 THEN 1 ELSE 0 END),
            SUM(CASE WHEN vm.status = -2 THEN 1 ELSE 0 END)
        FROM virtual_machine vm
        WHERE (:userId is null or vm.created_user = :userId)
    """, nativeQuery = true)
    StatisticCount countVm(String userId);

    @Query(value = """
        SELECT
            MONTH(vm.created_at) AS month,
            COUNT(vm.id), 1
        FROM virtual_machine vm
        WHERE YEAR(vm.created_at) = :year
            AND (:userId IS NULL OR vm.created_user = :userId)
        GROUP BY month
    """, nativeQuery = true)
    List<StatisticCount> countByYear(Integer year, String userId);

    Optional<VirtualMachine> findByCode(String code);

    @Query("SELECT COALESCE(SUM(vm.vcpu), 0), COALESCE(SUM(vm.ram), 0.0) FROM VirtualMachine vm WHERE vm.status IN (0, 1)")
    List<Object[]> sumAllocatedResources();

    @Query("""
        SELECT ci.os, COUNT(vm.id) 
        FROM VirtualMachine vm 
        JOIN CloudImage ci ON vm.cloudImageId = ci.id 
        WHERE vm.status >= 0
        GROUP BY ci.os 
        ORDER BY COUNT(vm.id) DESC
    """)
    List<Object[]> findTopOSUsage();

    @Query(value = """
        SELECT f.name, COUNT(vm.id)
        FROM virtual_machine vm 
        JOIN flavor f ON vm.ram = f.ram AND vm.vcpu = f.vcpu AND vm.root_disk = f.root_disk 
        WHERE vm.status >= 0
        GROUP BY f.name 
        ORDER BY COUNT(vm.id) DESC
    """, nativeQuery = true)
    List<Object[]> findTopFlavorUsage();

    Optional<VirtualMachine> findByIdAndStatus(String id, int stauts);

    @Modifying
    @Query("UPDATE VirtualMachine vm SET vm.status = :status WHERE vm.id = :id")
    void updateStatus(@Param("id") String id, @Param("status") int status);

    List<VirtualMachine> findAllByCreatedUserAndStatus(String createdUser, int status);

    List<VirtualMachine> findAllByCreatedUserAndStatusNot(String createdUser, int status);

    List<VirtualMachine> findAllByPrevServerId(String id);

    @Modifying
    @Query("""
        UPDATE VirtualMachine vm
        SET
            vm.prevServerId = :prevServerId
        WHERE vm.id IN (:vmIds)
    """)
    int updatePrevServerId(List<String> vmIds, String prevServerId);
}