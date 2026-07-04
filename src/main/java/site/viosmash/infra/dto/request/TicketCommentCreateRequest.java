package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
public class TicketCommentCreateRequest {

    private String content;

    private java.util.List<String> images;
}
