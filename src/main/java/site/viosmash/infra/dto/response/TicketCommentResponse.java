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

    public TicketCommentResponse(String id, String ticketId, String content,
                                 LocalDateTime createdAt, String createdUser,
                                 String createdUserName) {
        this.id = id;
        this.ticketId = ticketId;
        this.content = content;
        this.createdAt = createdAt;
        this.createdUser = createdUser;
        this.createdUserName = createdUserName;
    }
}
