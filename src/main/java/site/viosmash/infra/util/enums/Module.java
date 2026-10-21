package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
public enum Module {

    VIRTUAL_MACHINE(1),
    SERVER(2),
    VOLUME(3),
    AUTH(4),
    USER(5),
    FIREWALL(6),
    NETWORK(7),
    ROUTER(8),
    SSH_KEY(9),
    TICKET(10),
    FLAVOR(11),
    SYSTEM_FEATURE(12);;

    @Getter
    private final int value;
}
