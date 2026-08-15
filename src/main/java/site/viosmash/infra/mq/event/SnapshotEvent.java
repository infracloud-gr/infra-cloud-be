package site.viosmash.infra.mq.event;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Data;
import lombok.experimental.FieldDefaults;

@Data
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class SnapshotEvent {

    String snapshotId;

    SnapshotAction action;

    String fromImage;

    String serverId;

    public static enum SnapshotAction {
        CREATE, DELETE, REVERT
    }
}
