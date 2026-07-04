package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
public enum TicketCategory {
    BILLING(0),
    TECHNICAL(1),
    FEATURE_REQUEST(2),
    OTHER(3);

    @Getter
    private final int value;
}
