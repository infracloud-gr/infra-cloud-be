package site.viosmash.infra.dto.request;

import lombok.*;
import lombok.experimental.FieldDefaults;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CloudflareRequest {

    private String type = "A";

    private String name;

    private String domain;

    private String content;

    private int ttl = 1400;

    private Boolean proxied = Boolean.FALSE;
}
