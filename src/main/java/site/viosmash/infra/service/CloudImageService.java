package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import site.viosmash.infra.dto.request.CloudImageCreateRequest;
import site.viosmash.infra.dto.response.CloudImageResponse;
import site.viosmash.infra.dto.response.ServerResponse;
import site.viosmash.infra.entity.CloudImage;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.repository.CloudImageRepository;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.OperatingSystemType;
import site.viosmash.infra.util.enums.ServerType;
import site.viosmash.infra.util.enums.Status;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CloudImageService {

    private final CloudImageRepository cloudImageRepository;

    public Page<CloudImageResponse> getList(Pageable pageable, String keyword, Integer os) {
        if (keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }

        return cloudImageRepository.findAllByKeyword(pageable, keyword, os);
    }

    public CloudImage getById(String id) {
        return this.cloudImageRepository
                .findById(id)
                .orElseThrow(() -> new IllegalArgumentException("not found cloud image"));
    }
}