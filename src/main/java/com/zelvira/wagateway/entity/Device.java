package com.zelvira.wagateway.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "devices")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Device {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(name = "session_id", nullable = false, unique = true)
    private String sessionId;

    @Column(name = "phone_number")
    private String phoneNumber;

    @Column(nullable = false)
    private String status = "DISCONNECTED";

    @Column(name = "is_default", nullable = false, columnDefinition = "boolean default false")
    private Boolean isDefault = false;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "is_otp_sender", nullable = false, columnDefinition = "boolean default false")
    private Boolean isOtpSender = false;

    @Column(name = "is_resender", nullable = false, columnDefinition = "boolean default false")
    private Boolean isResender = false;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    @PrePersist
    public void prePersist() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.isDefault == null) {
            this.isDefault = false;
        }
        if (this.isOtpSender == null) {
            this.isOtpSender = false;
        }
        if (this.isResender == null) {
            this.isResender = false;
        }
        if (this.status == null) {
            this.status = "DISCONNECTED";
        }
    }

    @PreUpdate
    public void preUpdate() {
        if (this.isDefault == null) {
            this.isDefault = false;
        }
        if (this.isOtpSender == null) {
            this.isOtpSender = false;
        }
        if (this.isResender == null) {
            this.isResender = false;
        }
        if (this.status == null) {
            this.status = "DISCONNECTED";
        }
    }
}
