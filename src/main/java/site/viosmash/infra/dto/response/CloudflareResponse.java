
package site.viosmash.infra.dto.response;

import lombok.Data;

@Data
public class CloudflareResponse {

    private String id;

    private String type;

    private String name;

    private String content;

    private boolean proxied;

    private int ttl;
}