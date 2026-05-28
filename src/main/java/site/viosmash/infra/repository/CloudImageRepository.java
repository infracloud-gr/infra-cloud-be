package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.dto.response.CloudImageResponse;
import site.viosmash.infra.entity.CloudImage;

public interface CloudImageRepository extends JpaRepository<CloudImage, String> {

    @Query("""
        SELECT new site.viosmash.infra.dto.response.CloudImageResponse(
           ci.id, ci.name, ci.version, ci.os, ci.description, ci.downloadUrl,
           ci.isDownloaded, ci.storageServerDownloadId
        )
        FROM CloudImage ci
        WHERE LOWER(ci.name) LIKE :keyword
            AND (:os IS NULL OR ci.os = :os)
            AND (:isDownloaded IS NULL OR ci.isDownloaded = :isDownloaded)
    """)
    Page<CloudImageResponse> findAllByKeyword(Pageable pageable, String keyword, Integer os, Boolean isDownloaded);
}