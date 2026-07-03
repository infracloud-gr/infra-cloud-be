package site.viosmash.infra.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
public class FileService {

    public List<String> uploadMultiple(MultipartFile[] files) {
        Path uploadPath = Paths.get("uploads");
        List<String> uploadedUrls = new ArrayList<>();
        try {
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            for (MultipartFile file : files) {
                if (!file.isEmpty()) {
                    String fileName = UUID.randomUUID().toString() + "_" + file.getOriginalFilename();
                    Path filePath = uploadPath.resolve(fileName);
                    Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
                    uploadedUrls.add("/uploads/" + fileName);
                }
            }
            return uploadedUrls;
        } catch (IOException e) {
            log.error("Lỗi khi upload ảnh", e);
            throw new RuntimeException("Lỗi khi upload ảnh", e);
        }
    }
}
