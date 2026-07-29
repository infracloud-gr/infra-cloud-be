package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ServerType {
    COMPUTE(0), STORAGE(1), ROUTER(2);

    private final int value;
}
