package site.viosmash.infra.mq.event;

import lombok.Data;

@Data
public class NatEvent {

    String networkId;

    Integer isEnableNat;
}
