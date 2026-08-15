package site.viosmash.infra.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import lombok.experimental.FieldDefaults;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TicketStatisticsResponse {
    Long totalTickets;
    Double avgResolutionTime;
    Double resolutionRate;
    Map<String, Long> statusDistribution;
}
