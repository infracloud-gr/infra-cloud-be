package site.viosmash.infra.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ResourceAllocationResponse {
    Long totalCpu;
    Long allocatedCpu;
    Double totalRam;
    Double allocatedRam;
}
