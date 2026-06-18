package site.viosmash.infra.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "metric")
@Data
public class Metric {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "machine_id")
    private String machineId;

    @Column(name = "machine_type")
    private int machineType;

    private Double cpuUsage;

    private Double ramUsage;

    private LocalDateTime collectedAt;
}