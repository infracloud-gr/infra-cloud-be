package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Entity
@Table(name = "chat_session")
@Accessors(chain = true)
public class ChatSession extends BaseEntity {

    @Column(nullable = false, name = "user_id")
    private String userId;

    private String title = "Cuộc hội thoại mới";

    @Column(name = "token_usage")
    private Integer tokenUsage = 0;
}
