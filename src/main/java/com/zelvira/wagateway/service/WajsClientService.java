package com.zelvira.wagateway.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

@Service
public class WajsClientService {

    @Value("${wajs.api.url:http://localhost:3001}")
    private String wajsApiUrl;

    private final RestTemplate restTemplate = new RestTemplate();

    public void sendMessage(String sessionId, String targetNumber, String message) {
        String url = wajsApiUrl + "/send";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> body = new HashMap<>();
        body.put("sessionId", sessionId);
        body.put("number", targetNumber);
        body.put("message", message);

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

        try {
            restTemplate.postForEntity(url, request, String.class);
            System.out.println("Sent message via WAJS to " + targetNumber);
        } catch (Exception e) {
            System.err.println("Failed to send message via WAJS: " + e.getMessage());
            throw new RuntimeException("Failed to send message via WAJS: " + e.getMessage(), e);
        }
    }

    public void sendMedia(String sessionId, String targetNumber, String mediaUrl, String caption) {
        if (mediaUrl == null || mediaUrl.trim().isEmpty()) {
            sendMessage(sessionId, targetNumber, caption);
            return;
        }

        String mimetype = "image/jpeg";
        String base64Data = null;
        String filename = "product.jpg";

        try {
            String trimmed = mediaUrl.trim();
            if (trimmed.startsWith("data:") && trimmed.contains(";base64,")) {
                int semiIdx = trimmed.indexOf(";base64,");
                mimetype = trimmed.substring(5, semiIdx);
                base64Data = trimmed.substring(semiIdx + 8);
                if (mimetype.contains("png")) filename = "product.png";
                else if (mimetype.contains("webp")) filename = "product.webp";
            } else if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                ResponseEntity<byte[]> imgResp = restTemplate.getForEntity(trimmed, byte[].class);
                if (imgResp.getBody() != null) {
                    base64Data = Base64.getEncoder().encodeToString(imgResp.getBody());
                    MediaType contentType = imgResp.getHeaders().getContentType();
                    if (contentType != null) {
                        mimetype = contentType.getType() + "/" + contentType.getSubtype();
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Failed to prepare media for WAJS, falling back to text: " + e.getMessage());
            sendMessage(sessionId, targetNumber, caption);
            return;
        }

        if (base64Data == null || base64Data.isEmpty()) {
            sendMessage(sessionId, targetNumber, caption);
            return;
        }

        String url = wajsApiUrl + "/send-media";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> body = new HashMap<>();
        body.put("sessionId", sessionId);
        body.put("number", targetNumber);
        body.put("base64", base64Data);
        body.put("mimetype", mimetype);
        body.put("filename", filename);
        body.put("caption", caption != null ? caption : "");

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

        try {
            restTemplate.postForEntity(url, request, String.class);
            System.out.println("Sent media via WAJS to " + targetNumber);
        } catch (Exception e) {
            System.err.println("Failed to send media via WAJS: " + e.getMessage());
            throw new RuntimeException("Failed to send media via WAJS: " + e.getMessage(), e);
        }
    }
}
