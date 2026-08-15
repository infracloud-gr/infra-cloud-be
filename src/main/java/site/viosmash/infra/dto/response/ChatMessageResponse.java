package site.viosmash.infra.dto.response;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class ChatMessageResponse {
    private String id;
    private String sessionId;
    private String senderRole;
    private String content;
    private String metadata;
    private List<String> images;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime modifiedAt;
}
