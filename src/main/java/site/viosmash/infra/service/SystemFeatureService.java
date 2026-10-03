package site.viosmash.infra.service;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import site.viosmash.infra.entity.SystemFeature;
import site.viosmash.infra.repository.SystemFeatureRepository;
import site.viosmash.infra.util.aspect.log.LogActivity;
import site.viosmash.infra.util.enums.Action;
import site.viosmash.infra.util.enums.Module;

import java.util.List;

@Service
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class SystemFeatureService {

    SystemFeatureRepository repository;

    @LogActivity(module = Module.SYSTEM_FEATURE, action = Action.CREATE, description = "Created System Feature: #{#feature.featureCode}")
    public SystemFeature createFeature(SystemFeature feature) {
        return repository.save(feature);
    }

    @LogActivity(module = Module.SYSTEM_FEATURE, action = Action.UPDATE, description = "Updated System Feature: #{#feature.featureCode}, enabled: #{#feature.isEnabled}")
    public SystemFeature updateFeature(SystemFeature feature) {
        return repository.save(feature);
    }

    @LogActivity(module = Module.SYSTEM_FEATURE, action = Action.DELETE, description = "Deleted System Feature: #{#id}")
    public void deleteFeature(String id) {
        repository.deleteById(id);
    }

    public Page<SystemFeature> getList(Pageable pageable, String keyword) {
        if (keyword != null && !keyword.trim().isEmpty()) {
            return repository.findByDescriptionContainingIgnoreCase(keyword.trim(), pageable);
        }
        return repository.findAll(pageable);
    }

    public SystemFeature getFeatureById(String id) {
        return repository.findById(id).orElse(null);
    }
}
