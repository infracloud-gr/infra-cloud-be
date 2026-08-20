package site.viosmash.infra.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationResponse {
    private String id;
    private String userId;
    private String title;
    private String message;
    private String category;
    private String severity;
    private boolean isRead;
    private String targetUrl;
    private String metadata;
    private LocalDateTime createdAt;
}
