package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

@Getter
@AllArgsConstructor
public enum OperatingSystemType {
    UBUNTU(1),
    CENTOS(2),
    DEBIAN(3);

    private final int value;

    public static OperatingSystemType of(Integer os) {
        return Arrays.stream(OperatingSystemType.values()).filter(o -> o.getValue() == os)
                .findFirst().get();
    }
}