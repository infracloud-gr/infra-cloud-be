package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
public enum Action {
    CREATE(1), UPDATE(2), DELETE(3), LOGIN(4);

    @Getter
    private final int value;
}
