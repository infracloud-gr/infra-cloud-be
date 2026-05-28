package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
public enum ProtocolType {
    TCP(1),
    UDP(2),
    ICMP(3);

    @Getter
    private final int value;
}