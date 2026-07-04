package site.viosmash.infra.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
public class TicketResponse {

    private String id;

    private String title;

    private String content;

    private Integer ticketStatus;

    private Integer priority;

    private Integer category;

    private LocalDateTime createdAt;

    private LocalDateTime modifiedAt;

    private String createdUser;

    private String createdUserName;

    private String modifiedBy;

    private String images;

    public TicketResponse(String id, String title, String content, Integer ticketStatus,
                          Integer priority, Integer category, LocalDateTime createdAt,
                          LocalDateTime modifiedAt, String createdUser, String createdUserName,
                          String modifiedBy) {
        this.id = id;
        this.title = title;
        this.content = content;
        this.ticketStatus = ticketStatus;
        this.priority = priority;
        this.category = category;
        this.createdAt = createdAt;
        this.modifiedAt = modifiedAt;
        this.createdUser = createdUser;
        this.createdUserName = createdUserName;
        this.modifiedBy = modifiedBy;
    }

    public TicketResponse(String id, String title, String content, Number ticketStatus,
                          Number priority, Number category, java.sql.Timestamp createdAt,
                          java.sql.Timestamp modifiedAt, String createdUser, String createdUserName,
                          String modifiedBy, String images) {
        this.id = id;
        this.title = title;
        this.content = content;
        this.ticketStatus = ticketStatus != null ? ticketStatus.intValue() : null;
        this.priority = priority != null ? priority.intValue() : null;
        this.category = category != null ? category.intValue() : null;
        this.createdAt = createdAt != null ? createdAt.toLocalDateTime() : null;
        this.modifiedAt = modifiedAt != null ? modifiedAt.toLocalDateTime() : null;
        this.createdUser = createdUser;
        this.createdUserName = createdUserName;
        this.modifiedBy = modifiedBy;
        this.images = images;
    }
}
