package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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


    @Query("""
        SELECT new new site.viosmash.infra.dto.response.VirtualMachineResponse(
            vm.id,
            vm.name,
            vm.ram,
            vm.vCpu,
            vm.rootDisk,
            vm.volumeId,
            vm.subnetId,
            vm.ip,
            vm.status,
            vm.password,
            vm.createdAt,
            new new site.viosmash.infra.dto.response.ServerResponse(
                cs.id,
                cs.ip,
                cs.name,
                cs.username,
                cs.password,
                cs.ram,
                cs.cpu,
                cs.rootDisk,
                cs.usedRam,
                cs.status,
                cs.sshPort,
                cs.macAddress,
                cs.domain
            )
        )
        FROM VirtualMachine vm
          JOIN ComputeServer cs ON vm.computeServerId = cs.id
        WHERE vm.id = :vmId
    """)
    Optional<VirtualMachineResponse> findOneById(@Param("vmId") String vmId);

    @Query("""
        SELECT new site.viosmash.controller.virutalMachine.vo.VirtualMachineRespVO(
            vm.id,
            vm.subnetId,
            vm.ip,
            vm.sshPrivateKey,
            vm.password,
            new site.viosmash.controller.computeServer.vo.ComputeServerRespVO(
                cs.id,
                cs.ip,
                cs.name,
                cs.username,
                cs.password,
                cs.ram,
                cs.cpu,
                cs.rootDisk,
                cs.usedRam,
                cs.status,
                cs.sshPort,
                cs.macAddress,
                cs.domain
            )
        )
        FROM VirtualMachine vm
          JOIN ComputeServer cs ON vm.computeServerId = cs.id
        WHERE vm.status = 1 AND cs.status = 1
    """)
    List<VirtualMachineResponse> getList();
}