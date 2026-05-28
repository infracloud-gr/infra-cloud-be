package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
public enum VolumeStatus {
    AVAILABLE(1),
    IN_USE(2);

    @Getter
    private final int value;
}