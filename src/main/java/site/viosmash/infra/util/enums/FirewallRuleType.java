package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

@AllArgsConstructor
public enum FirewallRuleType {
    INBOUND(0),
    OUTBOUND(1),
    FORWARD(2);

    @Getter
    private final int value;

    public static String getName(int value) {
        return Arrays.stream(FirewallRuleType.values())
                .filter(r -> r.value == value)
                .findFirst().get().name();
    }
}