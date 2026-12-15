package com.zelvira.wagateway.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "campaigns")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Campaign {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(name = "target_type", nullable = false)
    private String targetType;

    @Column(name = "device_id")
    private Long deviceId;

    @Column(name = "message_template", nullable = false, columnDefinition = "TEXT")
    private String messageTemplate;

    @Column(name = "media_url", columnDefinition = "TEXT")
    private String mediaUrl;

    private String status; // e.g., scheduled, running, completed

    @Column(name = "sent_count")
    private Integer sentCount = 0;

    @Column(name = "total_count")
    private Integer totalCount = 0;

    @org.hibernate.annotations.Formula("(SELECT COUNT(l.id) FROM campaign_logs l WHERE l.campaign_id = id AND l.status = 'FAILED')")
    private Integer failedCount = 0;

    @Column(name = "min_delay_seconds")
    private Integer minDelaySeconds = 15;

    @Column(name = "max_delay_seconds")
    private Integer maxDelaySeconds = 35;

    @Column(name = "batch_size")
    private Integer batchSize = 25;

    @Column(name = "batch_rest_seconds")
    private Integer batchRestSeconds = 120;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    @com.fasterxml.jackson.annotation.JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private Organization organization;
}
