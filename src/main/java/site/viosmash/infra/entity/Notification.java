package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

@Data
@EqualsAndHashCode(callSuper = true)
@Table(name = "notifications")
@Entity
@Accessors(chain = true)
public class Notification extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "message", length = 1000)
    private String message;

    @Column(name = "category", length = 50, nullable = false)
    private String category; // COMPUTE, STORAGE, NETWORK, TICKET, SYSTEM

    @Column(name = "severity", length = 20, nullable = false)
    private String severity; // info, success, warning, error

    @Column(name = "is_read", nullable = false)
    private boolean isRead = false;

    @Column(name = "target_url", length = 255)
    private String targetUrl;

    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;
}
