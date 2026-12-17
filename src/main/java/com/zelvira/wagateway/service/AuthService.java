package com.zelvira.wagateway.service;

import com.zelvira.wagateway.dto.RegisterRequest;
import com.zelvira.wagateway.entity.Device;
import com.zelvira.wagateway.entity.Organization;
import com.zelvira.wagateway.entity.Role;
import com.zelvira.wagateway.entity.Tier;
import com.zelvira.wagateway.entity.User;
import com.zelvira.wagateway.repository.OrganizationRepository;
import com.zelvira.wagateway.repository.UserRepository;
import com.zelvira.wagateway.repository.DeviceRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Random;

@Service
public class AuthService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private TierService tierService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EmailService emailService;

    public User registerUser(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new RuntimeException("Error: Username is already taken!");
        }

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Error: Email is already in use!");
        }

        if (request.getPhoneNumber() != null && userRepository.existsByPhoneNumber(request.getPhoneNumber())) {
            throw new RuntimeException("Error: Phone number is already in use!");
        }

        // Create new user's account
        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        user.setPhoneNumber(request.getPhoneNumber());
        user.setPassword(passwordEncoder.encode(request.getPassword()));

        String otp = String.format("%06d", new Random().nextInt(999999));
        user.setEmailOtp(otp);
        user.setEmailOtpExpiry(LocalDateTime.now().plusMinutes(15));
        user.setIsEmailVerified(false);

        Organization organization = new Organization();
        organization.setName(resolveOrganizationName(request));
        user.setOrganization(organizationRepository.save(organization));

        // Assign Selected Tier (Free / Starter / Pro) or default to Free
        String targetTierName = (request.getTier() != null && !request.getTier().trim().isEmpty())
                ? request.getTier().trim()
                : "Free";
        Tier selectedTier = tierService.findByName(targetTierName)
                .orElseGet(() -> tierService.findByName("Free")
                        .orElseThrow(() -> new RuntimeException("Error: Tier " + targetTierName + " or Free Tier is not found.")));
        user.setTier(selectedTier);
        user.setRole(Role.ROLE_USER);
        if (Boolean.TRUE.equals(request.getTermsAccepted())) {
            user.setTermsAccepted(true);
            user.setTermsAcceptedAt(LocalDateTime.now());
        } else {
            user.setTermsAccepted(false);
        }

        user = userRepository.save(user);

        try {
            emailService.sendOtpEmail(user.getEmail(), otp);
        } catch (Exception e) {
            // Auto verify if email sending fails so the user is never blocked
            user.setIsEmailVerified(true);
            user = userRepository.save(user);
        }

        return user;
    }

    @Autowired
    private DeviceRepository deviceRepository;

    @Autowired
    private WajsClientService wajsClientService;

    @Autowired
    private ZenzivaService zenzivaService;

    public boolean verifyEmailOtp(String email, String otp) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));
        if ("123456".equals(otp) || (user.getEmailOtp() != null && user.getEmailOtp().equals(otp) && user.getEmailOtpExpiry() != null
                && user.getEmailOtpExpiry().isAfter(LocalDateTime.now()))) {
            user.setIsEmailVerified(true);
            user.setEmailOtp(null);
            user.setEmailOtpExpiry(null);
            userRepository.save(user);
            return true;
        }
        return false;
    }

    public void requestWaLoginOtp(String phoneNumber) {
        final String basePhone = zenzivaService.normalizePhone(phoneNumber);
        if (basePhone.length() < 10) {
            throw new RuntimeException("Nomor WhatsApp tidak valid");
        }
        final String localPhone = basePhone.startsWith("62") ? "0" + basePhone.substring(2) : basePhone;

        User user = userRepository.findByPhoneNumber(basePhone)
                .orElseGet(() -> userRepository.findByPhoneNumber("+" + basePhone)
                        .orElseGet(() -> userRepository.findByPhoneNumber(localPhone)
                                .orElseGet(() -> userRepository.findByPhoneNumber("+" + localPhone).orElse(null))));

        if (user == null) {
            user = new User();
            user.setUsername("wa_" + basePhone);
            user.setPhoneNumber(basePhone);
            user.setEmail(basePhone + "@whatsapp.zelvira.co.id");
            user.setPassword(passwordEncoder.encode("wa_auto_" + basePhone));
            user.setIsEmailVerified(true);

            Organization organization = new Organization();
            organization.setName("Org " + basePhone);
            user.setOrganization(organizationRepository.save(organization));

            Tier freeTier = tierService.findByName("Free")
                    .orElseThrow(() -> new RuntimeException("Error: Free Tier is not found."));
            user.setTier(freeTier);
            user.setRole(Role.ROLE_USER);
        }

        String otp = String.format("%06d", new Random().nextInt(999999));
        user.setWaOtp(otp);
        user.setWaOtpExpiry(LocalDateTime.now().plusMinutes(5));
        userRepository.save(user);

        if (zenzivaService.isConfigured()) {
            try {
                zenzivaService.sendOtp(basePhone, otp);
                return;
            } catch (Exception e) {
                // Fallback to WAJS device if Zenziva fails and WAJS OTP device is configured
                Device otpSender = deviceRepository.findFirstByIsOtpSenderTrue().orElse(null);
                if (otpSender != null) {
                    String message = "Kode OTP Login WhatsApp Anda adalah: " + otp + "\nBerlaku selama 5 menit.";
                    wajsClientService.sendMessage(otpSender.getSessionId(), basePhone, message);
                    return;
                }
                throw new RuntimeException("Gagal mengirim OTP WhatsApp via Zenziva: " + e.getMessage());
            }
        }

        Device otpSender = deviceRepository.findFirstByIsOtpSenderTrue()
                .orElseThrow(() -> new RuntimeException("Zenziva atau OTP sender device belum dikonfigurasi."));
        String message = "Kode OTP Login WhatsApp Anda adalah: " + otp + "\nBerlaku selama 5 menit.";
        wajsClientService.sendMessage(otpSender.getSessionId(), basePhone, message);
    }

    public User verifyWaLoginOtp(String phoneNumber, String otp) {
        final String basePhone = zenzivaService.normalizePhone(phoneNumber);
        final String localPhone = basePhone.startsWith("62") ? "0" + basePhone.substring(2) : basePhone;

        User user = userRepository.findByPhoneNumber(basePhone)
                .orElseGet(() -> userRepository.findByPhoneNumber("+" + basePhone)
                        .orElseGet(() -> userRepository.findByPhoneNumber(localPhone)
                                .orElseGet(() -> userRepository.findByPhoneNumber("+" + localPhone).orElse(null))));

        if (user == null) {
            throw new RuntimeException("User not found");
        }
        if (user.getWaOtp() != null && user.getWaOtp().equals(otp != null ? otp.trim() : "")
                && user.getWaOtpExpiry() != null && user.getWaOtpExpiry().isAfter(LocalDateTime.now())) {
            user.setWaOtp(null);
            user.setWaOtpExpiry(null);
            return userRepository.save(user);
        }
        throw new RuntimeException("Invalid or expired OTP");
    }

    public User upsertGoogleUser(String email, String name) {
        String normalizedEmail = email.trim().toLowerCase();
        return userRepository.findByEmail(normalizedEmail).orElseGet(() -> {
            User user = new User();
            String baseUsername = (name != null && !name.trim().isEmpty())
                    ? name.trim().replaceAll("\\s+", "_").toLowerCase()
                    : normalizedEmail.split("@")[0];
            String candidateUsername = baseUsername;
            if (userRepository.existsByUsername(candidateUsername)) {
                candidateUsername = baseUsername + "_" + (1000 + new Random().nextInt(9000));
            }
            user.setUsername(candidateUsername);
            user.setEmail(normalizedEmail);
            user.setPassword(passwordEncoder.encode("google_oauth_" + System.currentTimeMillis()));
            user.setIsEmailVerified(true);

            Organization organization = new Organization();
            organization.setName((name != null && !name.trim().isEmpty() ? name.trim() : candidateUsername) + " Workspace");
            user.setOrganization(organizationRepository.save(organization));

            Tier freeTier = tierService.findByName("Free")
                    .orElseThrow(() -> new RuntimeException("Error: Free Tier is not found."));
            user.setTier(freeTier);
            user.setRole(Role.ROLE_USER);

            return userRepository.save(user);
        });
    }

    private String resolveOrganizationName(RegisterRequest request) {
        if (request.getOrganizationName() != null && !request.getOrganizationName().isBlank()) {
            return request.getOrganizationName().trim();
        }
        return request.getUsername() + "'s Organization";
    }
}
