package site.viosmash.infra.util.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum MachineType {

    SERVER(0), VM(1);

    private final int value;
}
