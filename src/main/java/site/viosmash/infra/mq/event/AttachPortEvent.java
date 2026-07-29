package site.viosmash.infra.mq.event;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AttachPortEvent {

    String portId;

    String libvirtNetworkName;

    String ovsNetworkName;

    String routerName;

    String ipCidr;

    int vlanId;
}
