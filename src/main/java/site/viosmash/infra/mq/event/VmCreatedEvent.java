package site.viosmash.infra.mq.event;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class VmCreatedEvent {

    private String id;

    private int status;
}
