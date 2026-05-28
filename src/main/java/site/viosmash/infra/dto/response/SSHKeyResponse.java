package site.viosmash.infra.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
public class SSHKeyResponse {

    private String id;

    private String name;

    private String privateKey;

    private String publicKey;

    private LocalDateTime createdAt;

    public SSHKeyResponse(String id, String name, String privateKey, String publicKey, LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.privateKey = privateKey;
        this.publicKey = publicKey;
        this.createdAt = createdAt;
    }
}