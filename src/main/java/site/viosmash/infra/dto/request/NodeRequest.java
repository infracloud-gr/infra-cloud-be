package site.viosmash.infra.dto.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Accessors(chain = true)
public class NodeRequest {

    private String username;

    private String password;

    private String ip;

    private int sshPort;

    private String sshPrivateKey;
}