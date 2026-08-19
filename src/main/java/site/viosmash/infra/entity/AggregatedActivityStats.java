package site.viosmash.infra.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import java.time.LocalDate;

@Data
@Entity
@Table(name = "aggregated_activity_stats", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"log_date", "module", "action"})
})
@FieldDefaults(level = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AggregatedActivityStats {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "log_date", nullable = false)
    LocalDate logDate;

    @Column(nullable = false)
    int module;

    @Column(nullable = false)
    int action;

    @Column(name = "success_count", nullable = false)
    long successCount;

    @Column(name = "failed_count", nullable = false)
    long failedCount;
}
