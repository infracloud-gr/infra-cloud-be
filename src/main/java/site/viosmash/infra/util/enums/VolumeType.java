package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
public enum VolumeType {
    ROOT_DISK(1), DATA_DISK(2);

    @Getter
    private final int value;
}