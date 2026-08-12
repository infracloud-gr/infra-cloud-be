package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.experimental.Accessors;
import site.viosmash.infra.util.converter.StringListConverter;

import java.util.ArrayList;
import java.util.List;

@Data
@Entity
@Table(name = "chat_message")
@Accessors(chain = true)
public class ChatMessage extends BaseEntity {

    @Column(nullable = false, name = "session_id")
    private String sessionId;

    @Column(nullable = false, name = "sender_role")
    private String senderRole; // user, assistant, system

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(columnDefinition = "TEXT")
    private String metadata; // json metadata

    @Convert(converter = StringListConverter.class)
    @Column(name = "images", columnDefinition = "TEXT")
    private List<String> images = new ArrayList<>();
}
