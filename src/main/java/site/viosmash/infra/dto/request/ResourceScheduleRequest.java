package site.viosmash.infra.dto.request;

import lombok.AccessLevel;
import lombok.Data;
import lombok.experimental.FieldDefaults;

@Data
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ResourceScheduleRequest {

    Integer cpu;

    Float ram;

    Float disk;
}
