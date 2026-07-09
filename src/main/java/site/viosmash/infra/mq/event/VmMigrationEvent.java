package site.viosmash.infra.mq.event;

import lombok.AccessLevel;
import lombok.Data;
import lombok.experimental.FieldDefaults;

@FieldDefaults(level = AccessLevel.PACKAGE)
@Data
public class VmMigrationEvent {

    String curServerId;

    String desServerId;

    String vmId;
}
