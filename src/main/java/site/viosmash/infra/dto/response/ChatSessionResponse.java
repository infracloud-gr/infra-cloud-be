package site.viosmash.infra.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ChatSessionResponse {
    private String id;
    private String userId;
    private String title;
    private Integer tokenUsage;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime modifiedAt;
}
