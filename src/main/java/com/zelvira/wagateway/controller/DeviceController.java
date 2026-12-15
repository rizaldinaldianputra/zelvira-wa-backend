package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.entity.Device;
import com.zelvira.wagateway.service.DeviceService;
import com.zelvira.wagateway.service.WajsClientService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/devices")
public class DeviceController {

    @Autowired
    private DeviceService deviceService;

    @Autowired
    private WajsClientService wajsClientService;

    // We use RestTemplate to communicate with the Node.js WAJS engine
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${wajs.api.url:http://localhost:3001}")
    private String wajsUrl;

    @GetMapping
    public List<Device> getAllDevices() {
        syncFromWajsQuietly();
        return deviceService.findAll();
    }

    @PostMapping("/sync")
    public ResponseEntity<?> syncDevices() {
        syncFromWajsQuietly();
        return ResponseEntity.ok(deviceService.findAll());
    }

    private void syncFromWajsQuietly() {
        try {
            Map response = restTemplate.getForObject(wajsUrl + "/sessions", Map.class);
            if (response != null && "success".equals(response.get("status"))) {
                List<Map<String, Object>> sessions = (List<Map<String, Object>>) response.get("data");
                if (sessions != null) {
                    for (Map<String, Object> session : sessions) {
                        String sessionId = (String) session.get("sessionId");
                        String status = (String) session.get("status");
                        String phone = (String) session.get("phone");
                        if (sessionId != null) {
                            deviceService.syncDeviceFromEngine(sessionId, status, phone);
                        }
                    }
                }
            }
        } catch (Exception e) {
            // WAJS not reachable or timing out, continue silently
        }
    }

    @PostMapping("/init-session")
    public ResponseEntity<?> initSession() {
        String sessionId = "device-" + System.currentTimeMillis();
        try {
            restTemplate.postForObject(wajsUrl + "/sessions/init",
                    Map.of("sessionId", sessionId), String.class);
            return ResponseEntity.ok(Map.of("sessionId", sessionId));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", "Failed to reach WAJS engine: " + e.getMessage()));
        }
    }

    @PostMapping
    public ResponseEntity<?> createDevice(@RequestBody Device device) {
        device.setId(null);
        if (device.getSessionId() == null || device.getSessionId().isEmpty()) {
            device.setSessionId("device-" + System.currentTimeMillis());
            // Notify WAJS to initialize this session if it wasn't pre-initialized
            try {
                restTemplate.postForObject(wajsUrl + "/sessions/init",
                        Map.of("sessionId", device.getSessionId()), String.class);
            } catch (Exception e) {
                System.err.println("Failed to reach WAJS engine: " + e.getMessage());
            }
        }
        if (device.getStatus() == null) {
            device.setStatus("DISCONNECTED");
        }

        Device saved = deviceService.save(device);
        return ResponseEntity.ok(saved);
    }

    @Autowired
    private com.zelvira.wagateway.service.CurrentUserService currentUserService;

    @PutMapping("/{id}")
    public ResponseEntity<?> updateDevice(@PathVariable Long id, @RequestBody Device deviceDetails) {
        return deviceService.findById(id).map(device -> {
            if (deviceDetails.getName() != null)
                device.setName(deviceDetails.getName());
            if (deviceDetails.getIsDefault() != null)
                device.setIsDefault(deviceDetails.getIsDefault());

            // Handle Super Admin settings
            if (currentUserService.getCurrentUser().getRole() == com.zelvira.wagateway.entity.Role.ROLE_SUPER_ADMIN) {
                if (deviceDetails.getIsOtpSender() != null) {
                    device.setIsOtpSender(deviceDetails.getIsOtpSender());
                }
                if (deviceDetails.getIsResender() != null) {
                    device.setIsResender(deviceDetails.getIsResender());
                }
            }

            // Sync status/phone from WAJS engine if requested
            if (deviceDetails.getStatus() != null)
                device.setStatus(deviceDetails.getStatus());
            if (deviceDetails.getPhoneNumber() != null)
                device.setPhoneNumber(deviceDetails.getPhoneNumber());

            return ResponseEntity.ok(deviceService.save(device));
        }).orElse(ResponseEntity.notFound().build());
    }

    // Webhook/polling endpoint to fetch QR/status from WAJS
    @GetMapping("/{id}/status")
    public ResponseEntity<?> getDeviceStatus(@PathVariable Long id) {
        return deviceService.findById(id).map(device -> {
            try {
                Map response = restTemplate.getForObject(wajsUrl + "/sessions/" + device.getSessionId() + "/status",
                        Map.class);
                if (response != null && "success".equals(response.get("status"))) {
                    String status = (String) response.get("sessionStatus");
                    String phone = (String) response.get("phone");

                    if (status != null && !status.equals(device.getStatus())) {
                        device.setStatus(status);
                    }
                    if (phone != null && !phone.equals(device.getPhoneNumber())) {
                        device.setPhoneNumber(phone);
                    }

                    deviceService.save(device);
                    response.put("device", device);
                    return ResponseEntity.ok(response);
                }
            } catch (Exception e) {
                // Engine might be down
                device.setStatus("DISCONNECTED");
                deviceService.save(device);
            }
            return ResponseEntity.ok(Map.of("status", "error", "device", device));
        }).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/session-status/{sessionId}")
    public ResponseEntity<?> getSessionStatusBySessionId(@PathVariable String sessionId) {
        try {
            Map response = restTemplate.getForObject(wajsUrl + "/sessions/" + sessionId + "/status", Map.class);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteDevice(@PathVariable Long id) {
        return deviceService.findById(id).map(device -> {
            try {
                restTemplate.delete(wajsUrl + "/sessions/" + device.getSessionId());
            } catch (Exception e) {
                System.err.println("Failed to delete session on WAJS engine: " + e.getMessage());
            }
            deviceService.deleteById(id);
            return ResponseEntity.ok().build();
        }).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/test")
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> testDeviceConnection(@PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {
        return deviceService.findById(id).map(device -> {
            try {
                Map<String, Object> statusResp = restTemplate.getForObject(
                        wajsUrl + "/sessions/" + device.getSessionId() + "/status", Map.class);
                String sessionStatus = statusResp != null && statusResp.get("sessionStatus") != null
                        ? statusResp.get("sessionStatus").toString()
                        : "UNKNOWN";
                String livePhone = statusResp != null && statusResp.get("phone") != null
                        ? statusResp.get("phone").toString()
                        : device.getPhoneNumber();

                if (!"READY".equalsIgnoreCase(sessionStatus)) {
                    device.setStatus(sessionStatus);
                    deviceService.save(device);
                    return ResponseEntity.badRequest().body(Map.of(
                            "status", "error",
                            "sessionStatus", sessionStatus,
                            "message", "Session WAJS belum READY (status: " + sessionStatus
                                    + "). Silakan scan QR ulang di menu Devices."));
                }

                if (livePhone != null && !livePhone.isBlank()) {
                    device.setPhoneNumber(livePhone);
                }
                device.setStatus("READY");
                deviceService.save(device);

                String targetNumber = body != null && body.get("targetNumber") != null
                        && !body.get("targetNumber").trim().isEmpty()
                                ? body.get("targetNumber").trim()
                                : livePhone;

                if (targetNumber == null || targetNumber.isBlank()) {
                    return ResponseEntity.badRequest().body(Map.of(
                            "status", "error",
                            "sessionStatus", "READY",
                            "message", "Nomor tujuan test tidak tersedia."));
                }

                String customMsg = body != null && body.get("message") != null
                        && !body.get("message").trim().isEmpty()
                                ? body.get("message").trim()
                                : "✅ Test Koneksi Zelvira WA Gateway berhasil! Perangkat \"" + device.getName()
                                        + "\" aktif dan siap mengirim pesan.";

                wajsClientService.sendMessage(device.getSessionId(), targetNumber, customMsg);

                return ResponseEntity.ok(Map.of(
                        "status", "success",
                        "sessionStatus", "READY",
                        "phone", livePhone != null ? livePhone : "",
                        "targetNumber", targetNumber,
                        "message", "WA Gateway terhubung (READY) dan pesan test berhasil dikirim ke " + targetNumber));
            } catch (HttpClientErrorException.NotFound nf) {
                device.setStatus("DISCONNECTED");
                deviceService.save(device);
                return ResponseEntity.badRequest().body(Map.of(
                        "status", "error",
                        "sessionStatus", "DISCONNECTED",
                        "message", "Session " + device.getSessionId()
                                + " tidak ditemukan di engine WAJS (folder sesi .wwebjs_auth kosong). Silakan hapus perangkat ini lalu Add Device & scan QR ulang di menu Devices."));
            } catch (Exception e) {
                return ResponseEntity.badRequest().body(Map.of(
                        "status", "error",
                        "message", "Gagal melakukan test koneksi WA Gateway: " + e.getMessage()));
            }
        }).orElse(ResponseEntity.notFound().build());
    }
}
