package site.viosmash.infra.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
public class TicketCommentResponse {

    private String id;

    private String ticketId;

    private String content;

    private LocalDateTime createdAt;

    private String createdUser;

    private String createdUserName;

    private String images;

    public TicketCommentResponse(String id, String ticketId, String content,
                                 java.sql.Timestamp createdAt, String createdUser,
                                 String createdUserName, String images) {
        this.id = id;
        this.ticketId = ticketId;
        this.content = content;
        this.createdAt = createdAt != null ? createdAt.toLocalDateTime() : null;
        this.createdUser = createdUser;
        this.createdUserName = createdUserName;
        this.images = images;
    }
}
