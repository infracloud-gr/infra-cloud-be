package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import site.viosmash.infra.util.enums.Constant;

@Data
public class CloudImageCreateRequest {

    private String name;

    @NotNull(message = "OS can't be null")
    private Integer os;

    @NotEmpty(message = "version can't be null")
    private String version;

    private String description;

    @Pattern(regexp = Constant.URL_REGEX, message = "Your url invalid")
    private String downloadUrl;
}