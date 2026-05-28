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

    private final ServerRepository serverRepository;

    private final Util util;

    public CloudImage create(CloudImageCreateRequest req) {
        List<Server> servers = serverRepository.findAllByKeyword(ServerType.STORAGE.getValue(), null, Status.ACTIVE.getValue());

        if (CollectionUtils.isEmpty(servers)) {
            throw new IllegalArgumentException("Không tìm thấy máy chủ lưu chữ để tải cloud image");
        }

        Server storageServer = servers.get(0);
        CloudImage cloudImage = util.copy(req, CloudImage.class)
                .setName(OperatingSystemType.of(req.getOs()).name().toLowerCase() + "-" + req.getVersion() + ".img")
                .setIsDownloaded(false)
                .setStorageServerDownloadId(storageServer.getId());

        cloudImageRepository.save(cloudImage);
        return cloudImage;
    }

    public Page<CloudImageResponse> getList(Pageable pageable, String keyword, Integer os, Boolean isDownloaded) {
        if (keyword != null) {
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
        return this.cloudImageRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("not found cloud image"));
    }
}