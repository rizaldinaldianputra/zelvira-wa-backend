package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.entity.DeviceAiSetting;
import com.zelvira.wagateway.service.AiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/ai")
@Tag(name = "AI Router", description = "Multi-Model AI Assistant and Auto-responder endpoints")
public class AiController {

    @Autowired
    private AiService aiService;

    @GetMapping("/models")
    @Operation(summary = "Get list of available AI models supported by the router")
    public ResponseEntity<List<Map<String, Object>>> getAvailableModels() {
        return ResponseEntity.ok(aiService.getAvailableModels());
    }

    @GetMapping("/settings/{deviceId}")
    @Operation(summary = "Get AI configuration for a specific device")
    public ResponseEntity<DeviceAiSetting> getDeviceAiSetting(@PathVariable Long deviceId) {
        return ResponseEntity.ok(aiService.getOrCreateSetting(deviceId));
    }

    @PutMapping("/settings/{deviceId}")
    @Operation(summary = "Update AI configuration for a specific device")
    public ResponseEntity<DeviceAiSetting> updateDeviceAiSetting(
            @PathVariable Long deviceId,
            @RequestBody DeviceAiSetting request) {
        return ResponseEntity.ok(aiService.updateSetting(deviceId, request));
    }

    @PostMapping("/test")
    @Operation(summary = "Test AI prompt simulation directly from the Dashboard")
    public ResponseEntity<Map<String, Object>> testChatPrompt(@RequestBody Map<String, Object> request) {
        String model = (String) request.getOrDefault("model", "gemini-1.5-flash");
        String systemPrompt = (String) request.getOrDefault("systemPrompt", "");
        String message = (String) request.getOrDefault("message", "Halo");
        Double temperature = request.get("temperature") != null ? Double.valueOf(request.get("temperature").toString())
                : 0.7;
        String apiKey = (String) request.get("apiKey");
        String apiBase = (String) request.get("apiBase");

        String reply = aiService.testChat(model, systemPrompt, message, temperature, apiKey, apiBase);
        return ResponseEntity.ok(Map.of(
                "status", "success",
                "model", model,
                "reply", reply != null ? reply : "Tidak ada respon dari model."));
    }

    @DeleteMapping("/history/{sessionId}/{senderNumber}")
    @Operation(summary = "Reset / clear chat memory for a specific contact")
    public ResponseEntity<Map<String, String>> clearHistory(
            @PathVariable String sessionId,
            @PathVariable String senderNumber) {
        aiService.clearHistory(sessionId, senderNumber);
        return ResponseEntity.ok(Map.of("message", "Chat memory cleared successfully"));
    }
}
