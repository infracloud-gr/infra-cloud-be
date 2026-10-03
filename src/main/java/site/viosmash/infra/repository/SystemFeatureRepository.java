package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import site.viosmash.infra.entity.SystemFeature;

import java.util.Optional;

@Repository
public interface SystemFeatureRepository extends JpaRepository<SystemFeature, String> {
    Optional<SystemFeature> findByFeatureCode(Integer featureCode);

    Page<SystemFeature> findByDescriptionContainingIgnoreCase(String description, Pageable pageable);
}
