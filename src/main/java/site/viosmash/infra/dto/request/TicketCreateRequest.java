package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class TicketCreateRequest {

    @NotEmpty(message = "Tiêu đề không được để trống")
    private String title;

    @NotEmpty(message = "Nội dung không được để trống")
    private String content;

    @NotNull(message = "Độ ưu tiên không được để trống")
    private Integer priority;

    @NotNull(message = "Danh mục không được để trống")
    private Integer category;

    private java.util.List<String> images;
}
