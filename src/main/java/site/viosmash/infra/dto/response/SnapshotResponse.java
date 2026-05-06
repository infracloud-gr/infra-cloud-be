package site.viosmash.infra.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SnapshotResponse {

    private String id;

    private String name;

    private String description;

    private int size;

    private LocalDateTime createdAt;

    public SnapshotResponse(String id, String name, String description, int size, LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.size = size;
        this.createdAt = createdAt;
    }
}