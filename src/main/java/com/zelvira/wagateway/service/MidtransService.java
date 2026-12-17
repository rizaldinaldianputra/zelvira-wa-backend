package com.zelvira.wagateway.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

@Service
public class MidtransService {

    @Value("${midtrans.server-key:}")
    private String serverKey;

    @Value("${midtrans.client-key:}")
    private String clientKey;

    @Value("${midtrans.is-production:true}")
    private boolean isProduction;

    private final RestTemplate restTemplate = new RestTemplate();

    public String getClientKey() {
        return clientKey;
    }

    public boolean isProduction() {
        return isProduction;
    }

    private String snapTransactionsUrl() {
        return isProduction
                ? "https://app.midtrans.com/snap/v1/transactions"
                : "https://app.sandbox.midtrans.com/snap/v1/transactions";
    }

    private String statusUrl(String orderId) {
        String base = isProduction ? "https://api.midtrans.com" : "https://api.sandbox.midtrans.com";
        return base + "/v2/" + orderId + "/status";
    }

    private HttpHeaders authHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        String encoded = Base64.getEncoder().encodeToString((serverKey + ":").getBytes(StandardCharsets.UTF_8));
        headers.set("Authorization", "Basic " + encoded);
        return headers;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> createSnapTransaction(
            String orderId,
            long grossAmount,
            String itemName,
            String customerName,
            String customerEmail,
            String callbackUrl) {

        Map<String, Object> txDetails = new HashMap<>();
        txDetails.put("order_id", orderId);
        txDetails.put("gross_amount", grossAmount);

        Map<String, Object> item = new HashMap<>();
        item.put("id", "TIER-UPGRADE");
        item.put("price", grossAmount);
        item.put("quantity", 1);
        item.put("name", itemName != null && itemName.length() > 50 ? itemName.substring(0, 50) : itemName);

        Map<String, Object> customer = new HashMap<>();
        customer.put("first_name", customerName != null ? customerName : "User");
        if (customerEmail != null && !customerEmail.isBlank()) {
            customer.put("email", customerEmail);
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("transaction_details", txDetails);
        payload.put("item_details", List.of(item));
        payload.put("customer_details", customer);
        if (callbackUrl != null && !callbackUrl.isBlank()) {
            payload.put("callbacks", Map.of("finish", callbackUrl));
        }

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, authHeaders());
        ResponseEntity<Map> resp = restTemplate.postForEntity(snapTransactionsUrl(), entity, Map.class);
        if (resp.getBody() == null) {
            throw new RuntimeException("Empty response from Midtrans Snap API");
        }
        return resp.getBody();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getTransactionStatus(String orderId) {
        HttpEntity<Void> entity = new HttpEntity<>(authHeaders());
        ResponseEntity<Map> resp = restTemplate.exchange(statusUrl(orderId), HttpMethod.GET, entity, Map.class);
        return resp.getBody() != null ? resp.getBody() : Map.of();
    }

    public boolean verifyWebhookSignature(String orderId, String statusCode, String grossAmount, String signatureKey) {
        if (orderId == null || statusCode == null || grossAmount == null || signatureKey == null) {
            return false;
        }
        try {
            String raw = orderId + statusCode + grossAmount + serverKey;
            MessageDigest md = MessageDigest.getInstance("SHA-512");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString().equalsIgnoreCase(signatureKey);
        } catch (Exception e) {
            return false;
        }
    }
}
