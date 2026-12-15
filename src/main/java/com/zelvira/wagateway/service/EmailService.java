package com.zelvira.wagateway.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    @Autowired(required = false)
    private JavaMailSender mailSender;

    public void sendOtpEmail(String to, String otp) {
        log.info("Sending OTP verification email to: {}. Code: {}", to, otp);
        if (mailSender == null) {
            log.warn("JavaMailSender bean is not available. OTP for {} is: {}", to, otp);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(to);
            message.setSubject("ZelixaWA - Kode Verifikasi OTP");
            message.setText("Kode verifikasi OTP Anda adalah: " + otp + "\n\nKode ini berlaku selama 15 menit.\n\nSalam,\nTim ZelixaWA");
            mailSender.send(message);
            log.info("OTP email successfully dispatched to {}", to);
        } catch (Exception e) {
            log.error("Failed to send OTP email to {}: {}. Fallback OTP code is: {}", to, e.getMessage(), otp);
            // Don't re-throw to avoid aborting user registration if SMTP is failing
        }
    }
}
