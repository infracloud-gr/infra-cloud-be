package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
public class TicketCommentCreateRequest {

    @NotEmpty(message = "Nội dung bình luận không được để trống")
    private String content;
}
