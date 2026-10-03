package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
public enum Module {

    VIRTUAL_MACHINE(1), SERVER(2), VOLUME(3), AUTH(4), USER(5), SYSTEM_FEATURE(6);

    @Getter
    private final int value;
}
