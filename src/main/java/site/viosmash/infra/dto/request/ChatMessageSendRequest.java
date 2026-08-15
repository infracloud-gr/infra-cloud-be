package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class ChatMessageSendRequest {

    @NotEmpty(message = "Nội dung tin nhắn không được để trống")
    private String content;

    @NotEmpty(message = "Vai trò người gửi không được để trống")
    private String senderRole; // user, assistant, system

    private String metadata; // json string

    private List<String> images;
}
