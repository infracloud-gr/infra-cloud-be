package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.Data;
import lombok.experimental.Accessors;
import site.viosmash.infra.util.enums.Constant;

@Entity
@Table(name = "cloud_image")
@Data
@Accessors(chain = true)
public class CloudImage extends BaseEntity {

    @Column(unique = true)
    private String name;

    private String version;

    private Integer os;

    private String description;

    @Column(name = "download_url")
    private String downloadUrl;

    @Column(name = "is_downloaded")
    private Boolean isDownloaded;

    @Column(name = "storage_server_download_id")
    private String storageServerDownloadId;

    @Transient
    public String getDir() {
        return Constant.SERVER_STORAGE_PATH_ROOT + Constant.SERVER_STORAGE_PATH_CLOUD_IMAGE;
    }

    @Transient
    public String getMountDir() {
        return  String.format(Constant.SERVER_STORAGE_PATH_ROOT_MOUNT, storageServerDownloadId) + Constant.SERVER_STORAGE_PATH_CLOUD_IMAGE;
    }

    @Transient
    public String getFullMountPath() {
        return String.format("%s/%s", getMountDir(), name);
    }

    @Transient
    public String getFullPath() {
        return String.format("%s/%s",
                getDir(),
                name);
    }
}