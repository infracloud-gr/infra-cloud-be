package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
public enum Status {
    DELETING(-3), FAILED(-2), DELETED(-1), INACTIVE(0),
    ACTIVE(1), CREATING(2), HIDDEN(3), LOCKED(4), MAINTAIN(5);

    @Getter
    private final int value;
}