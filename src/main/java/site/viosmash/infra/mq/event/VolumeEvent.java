package site.viosmash.infra.mq.event;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class VolumeEvent {

    private String volumeId;

    private int status;

    private int action;
}
