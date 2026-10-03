package site.viosmash.infra.mq.event;

import lombok.AccessLevel;
import lombok.Data;
import lombok.experimental.FieldDefaults;

/**
 * Event published when a VM needs to be live-migrated from one compute node to another.
 * Follows the same resource-locking pattern as {@link VmUpdateConfigEvent}:
 * holding resources on the destination are pre-allocated before the event is fired,
 * and the listener releases/commits them upon completion.
 */
@FieldDefaults(level = AccessLevel.PRIVATE)
@Data
public class VmMigrationEvent {

    /** Source compute server id */
    String curServerId;

    /** Destination compute server id (holding resources already allocated) */
    String desServerId;

    String vmId;

    int vcpu;
    int ram;
    int rootDisk;
}
