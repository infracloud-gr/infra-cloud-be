package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
public enum TicketStatus {
    OPEN(0),
    PENDING(1),
    RESOLVED(2),
    CLOSED(3);

    @Getter
    private final int value;
}
