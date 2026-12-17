package com.zelvira.wagateway.entity;

import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "tier_id", nullable = true)
    private Tier tier;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    @Column(name = "phone_number", unique = true)
    private String phoneNumber;

    @Column(name = "is_email_verified", nullable = false, columnDefinition = "boolean default false")
    private Boolean isEmailVerified = false;

    @Column(name = "email_otp")
    private String emailOtp;

    @Column(name = "email_otp_expiry")
    private java.time.LocalDateTime emailOtpExpiry;

    @Column(name = "wa_otp")
    private String waOtp;

    @Column(name = "wa_otp_expiry")
    private java.time.LocalDateTime waOtpExpiry;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(name = "terms_accepted", columnDefinition = "boolean default false")
    private Boolean termsAccepted = false;

    @Column(name = "terms_accepted_at")
    private java.time.LocalDateTime termsAcceptedAt;
}
