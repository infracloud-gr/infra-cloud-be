package site.viosmash.infra.dto.request;

import lombok.AccessLevel;
import lombok.Data;
import lombok.experimental.FieldDefaults;

@Data
@FieldDefaults(level = AccessLevel.PRIVATE)
public class VirtualMachineRebuildRequest {

    String id;

    String cloudImageId;
}
