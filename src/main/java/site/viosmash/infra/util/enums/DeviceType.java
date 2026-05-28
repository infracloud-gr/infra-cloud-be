package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
public enum DeviceType {
    VM_INSTANCE(1),
    ROUTER(2);

    @Getter
    private final int value;
}