package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.response.CloudImageResponse;
import site.viosmash.infra.entity.CloudImage;
import site.viosmash.infra.repository.CloudImageRepository;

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