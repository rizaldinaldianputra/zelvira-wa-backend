package com.zelvira.wagateway.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

@Service
public class ZenzivaService {

    private static final Logger log = LoggerFactory.getLogger(ZenzivaService.class);

    @Value("${zenziva.api.url:https://console.zenziva.net/waofficial/api/sendWAOfficial/}")
    private String apiUrl;

    @Value("${zenziva.userkey:}")
    private String userKey;

    @Value("${zenziva.passkey:}")
    private String passKey;

    @Value("${zenziva.brand:Zelvira}")
    private String brand;

    private final RestTemplate restTemplate = new RestTemplate();

    public boolean isConfigured() {
        return userKey != null && !userKey.trim().isEmpty()
                && passKey != null && !passKey.trim().isEmpty();
    }

    public String normalizePhone(String phone) {
        if (phone == null) return "";
        String clean = phone.replaceAll("\\D", "");
        if (clean.isEmpty()) return "";
        if (clean.startsWith("0")) {
            return "62" + clean.substring(1);
        }
        if (!clean.startsWith("62")) {
            return "62" + clean;
        }
        return clean;
    }

    public void sendOtp(String phone, String otp) {
        if (!isConfigured()) {
            throw new RuntimeException("Zenziva credentials are not configured");
        }

        String normalized = normalizePhone(phone);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("userkey", userKey);
        form.add("passkey", passKey);
        form.add("to", normalized);
        form.add("brand", brand);
        form.add("otp", otp);

        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(form, headers);
        ResponseEntity<String> response = restTemplate.postForEntity(apiUrl, request, String.class);
        if (!response.getStatusCode().is2xxSuccessful()) {
            throw new RuntimeException("Zenziva API error: " + response.getStatusCode() + " - " + response.getBody());
        }
        log.info("Zenziva WA OTP sent to {}", normalized);
    }
}
