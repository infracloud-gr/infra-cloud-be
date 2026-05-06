package site.viosmash.infra.dto.request;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class VMInterfaceConfigRequest {

    private String ovs;

    private String name;

    private String mac;

    private String ip;

    private String gateway;

    private int vlanId;

    private List<String> dnses;
}