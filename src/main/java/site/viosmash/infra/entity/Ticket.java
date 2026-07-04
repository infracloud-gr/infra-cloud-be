package site.viosmash.infra.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.experimental.Accessors;
import site.viosmash.infra.util.converter.StringListConverter;
import site.viosmash.infra.util.enums.TicketCategory;
import site.viosmash.infra.util.enums.TicketPriority;
import site.viosmash.infra.util.enums.TicketStatus;

@Data
@Entity
@Table(name = "ticket")
@Accessors(chain = true)
public class Ticket extends BaseEntity {

    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(name = "ticket_status")
    private Integer ticketStatus = TicketStatus.OPEN.getValue();

    private Integer priority = TicketPriority.MEDIUM.getValue();

    private Integer category = TicketCategory.OTHER.getValue();

    @Convert(converter = StringListConverter.class)
    @Column(name = "images", columnDefinition = "TEXT")
    private java.util.List<String> images = new java.util.ArrayList<>();
}
