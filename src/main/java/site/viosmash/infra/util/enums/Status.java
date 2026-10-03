package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
public enum Status {
    DELETING(-3), FAILED(-2), DELETED(-1), INACTIVE(0),
    ACTIVE(1), CREATING(2), HIDDEN(3), LOCKED(4), MAINTAIN(5),
    UPDATING_CONFIG(6), UPDATE_CONFIG_ERROR(7), BUILD_IMAGE(8),
    MIGRATING(9), MIGRATE_FAILED(10);

    @Getter
    private final int value;
}