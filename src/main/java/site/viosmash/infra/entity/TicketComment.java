package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.experimental.Accessors;
import site.viosmash.infra.util.converter.StringListConverter;

@Data
@Entity
@Table(name = "ticket_comment")
@Accessors(chain = true)
public class TicketComment extends BaseEntity {

    @Column(nullable = false, name = "ticket_id")
    private String ticketId;

    @Column(columnDefinition = "TEXT")
    private String content;

    @jakarta.persistence.Convert(converter = StringListConverter.class)
    @Column(name = "images", columnDefinition = "TEXT")
    private java.util.List<String> images = new java.util.ArrayList<>();
}
