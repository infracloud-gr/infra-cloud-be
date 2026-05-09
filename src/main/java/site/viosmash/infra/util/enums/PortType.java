package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
public enum PortType {
    NAT(1), NORMAL(2);

    @Getter
    private final int value;
}