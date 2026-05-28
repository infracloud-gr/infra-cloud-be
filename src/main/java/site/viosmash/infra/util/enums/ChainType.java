package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
public enum ChainType {
    INPUT(0), OUTPUT(1), FORWARD(2),
    PREROUTING(3), POSTROUTING(4);

    @Getter
    private final int value;
}