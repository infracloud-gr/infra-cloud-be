package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class TicketUpdateRequest {

    private String title;

    private String content;

    private Integer ticketStatus;

    private Integer priority;

    private Integer category;

    private java.util.List<String> images;
}
