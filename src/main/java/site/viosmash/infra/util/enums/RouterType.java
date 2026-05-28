package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum RouterType {
    INTERNAL(1),
    EXTERNAL(2);

    private final int value;
}
