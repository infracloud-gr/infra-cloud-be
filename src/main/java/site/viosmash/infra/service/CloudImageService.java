package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import site.viosmash.infra.dto.request.CloudImageCreateRequest;
import site.viosmash.infra.dto.response.CloudImageResponse;
import site.viosmash.infra.entity.CloudImage;
import site.viosmash.infra.repository.CloudImageRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CloudImageService {

    private final CloudImageRepository cloudImageRepository;

    public CloudImage create(CloudImageCreateRequest req) {
        List<StorageServer> servers = storageServerRepository.findAllByStatus(Status.ACTIVE.getValue());
        if(CollectionUtils.isEmpty(servers)) {
            throw exception(400, "Không tìm thấy máy chủ lưu chữ để tải cloud image");
        }
        StorageServer storageServer = servers.get(0);
        CloudImage cloudImage = ObjectUtils.copy(
                req, CloudImage.class
        ).setName(OperatingSystem.of(req.getOs()).name().toLowerCase() + "-" + req.getVersion() + ".img")
                .setIsDownloaded(false)
                .setStorageServerDownloadId(storageServer.getId());
        cloudImageRepository.save(cloudImage);
        return cloudImage;
    }

    public Page<CloudImageResponse> getList(Pageable pageable, String keyword, Integer os, Boolean isDownloaded) {
        if(keyword != null) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }

        return cloudImageRepository.findAllByKeyword(pageable, keyword, os, isDownloaded);
    }


    public void deleteById(String id) {
        this.cloudImageRepository.deleteById(id);
    }

    public CloudImage getById(String id) {
        return this.cloudImageRepository.findById(id)
                .orElseThrow(() -> new ServiceException(404, "not found cloud image"));
    }
}