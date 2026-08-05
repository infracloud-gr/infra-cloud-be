package site.viosmash.infra.mq.event;

import lombok.Data;

@Data
public class PortForwardingEvent {

    private String portForwardingId;

    private int isDelete;
}
