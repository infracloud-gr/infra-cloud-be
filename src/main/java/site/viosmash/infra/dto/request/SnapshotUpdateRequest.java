package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class SnapshotUpdateRequest {

    private String name;

    private String description;
}