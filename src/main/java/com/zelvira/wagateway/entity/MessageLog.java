package com.zelvira.wagateway.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "message_logs")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MessageLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** IN = incoming from contact, OUT = outgoing sent by us */
    @Column(nullable = false)
    private String direction;

    @Column(name = "target_number", nullable = false)
    private String targetNumber;

    @Column(name = "sender_number")
    private String senderNumber;

    @Column(name = "message_content", columnDefinition = "TEXT")
    private String messageContent;

    /** SENT | FAILED | PENDING */
    @Column(nullable = false)
    private String status;

    /**
     * Optional: campaign name or source label (e.g. "Manual Chat", "Campaign
     * Promo")
     */
    @Column(name = "source_label")
    private String sourceLabel;

    /** Error reason if status = FAILED */
    @Column(name = "error_reason", columnDefinition = "TEXT")
    private String errorReason;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @com.fasterxml.jackson.annotation.JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.sentAt == null) {
            this.sentAt = LocalDateTime.now();
        }
    }
}
