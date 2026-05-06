package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class SnapshotCreateRequest {

    private String vmId;

    private String name;

    private String description;
}