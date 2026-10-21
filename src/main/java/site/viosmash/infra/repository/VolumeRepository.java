package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.dto.response.VolumeResponse;
import site.viosmash.infra.entity.Volume;

import java.util.List;

public interface VolumeRepository extends JpaRepository<Volume, String>{

    @Query("""
        SELECT new site.viosmash.infra.dto.response.VolumeResponse(
            v.id, v.name, v.description, v.sizeGB, v.status, v.virtualMachineId
        )
        FROM Volume v
        WHERE (:vmId IS NULL OR v.virtualMachineId = :vmId)
            AND (:status IS NULL OR v.status = :status)
            AND (:userId IS NULL OR v.createdUser = :userId)
    """)
    Page<VolumeResponse> findAllByKeyword(Pageable pageable, Integer status, String vmId, String userId);

    @Query("""
        SELECT v
        FROM Volume v
        WHERE (:vmId IS NULL OR v.virtualMachineId = :vmId)
            AND (:status IS NULL OR v.status = :status)
    """)
    List<Volume> findAllByKeyword(Integer status, String vmId);

    @Query("SELECT COALESCE(SUM(v.sizeGB), 0) FROM Volume v WHERE v.createdUser = :userId AND v.status != -1")
    Long sumSizeGbByUser(@org.springframework.data.repository.query.Param("userId") String userId);
}