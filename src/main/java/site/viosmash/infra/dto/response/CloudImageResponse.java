package site.viosmash.infra.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CloudImageResponse {

    private String id;

    private String name;

    private String version;

    private Integer os;

    private String description;

    private String downloadUrl;

    private Boolean isDownloaded;

    private String storageServerDownloadId;
}