package site.viosmash.infra.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
public class UserSessionResponse {

    private String id;

    private String userId;

    private String email;

    private LocalDateTime loggedInAt;

    private String remoteIp;

    private String userAgent;

    public UserSessionResponse(String id, String userId, String email, LocalDateTime loggedInAt, String remoteIp, String userAgent) {
        this.id = id;
        this.userId = userId;
        this.email = email;
        this.loggedInAt = loggedInAt;
        this.remoteIp = remoteIp;
        this.userAgent = userAgent;
    }
}