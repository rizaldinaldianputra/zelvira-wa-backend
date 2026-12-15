package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.entity.MessageLog;
import com.zelvira.wagateway.entity.Organization;
import com.zelvira.wagateway.service.MessageLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.zelvira.wagateway.service.AutoResponderRuleService;
import com.zelvira.wagateway.service.DeviceService;
import com.zelvira.wagateway.service.WajsClientService;
import java.util.Optional;

import java.util.List;
import java.util.Map;

@RestController
@Tag(name = "MessageLogs", description = "Message delivery log tracking")
public class MessageLogController {

    @Autowired
    private MessageLogService service;

    @Autowired
    private AutoResponderRuleService autoResponderRuleService;

    @Autowired
    private WajsClientService wajsClientService;

    @Autowired
    private com.zelvira.wagateway.service.AiService aiService;

    @Autowired
    private DeviceService deviceService;

    @Autowired
    private com.zelvira.wagateway.repository.DeviceRepository deviceRepository;

    @Autowired
    private com.zelvira.wagateway.repository.OrganizationRepository organizationRepository;

    // ─── Main CRUD endpoints (support both URL styles) ────────────────────────

    @GetMapping({ "/api/v1/message-logs", "/api/v1/messagelogs" })
    @Operation(summary = "Get all message logs, optionally filtered by status/direction")
    public List<MessageLog> getAll(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String direction) {
        return service.findByFilters(status, direction);
    }

    @GetMapping({ "/api/v1/message-logs/{id}", "/api/v1/messagelogs/{id}" })
    @Operation(summary = "Get a message log by ID")
    public ResponseEntity<MessageLog> getById(@PathVariable Long id) {
        return service.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping({ "/api/v1/message-logs", "/api/v1/messagelogs" })
    @Operation(summary = "Create a message log entry")
    public MessageLog create(@RequestBody MessageLog entity) {
        entity.setId(null);
        return service.save(entity);
    }

    @PutMapping({ "/api/v1/message-logs/{id}", "/api/v1/messagelogs/{id}" })
    @Operation(summary = "Update a message log entry")
    public ResponseEntity<MessageLog> update(@PathVariable Long id, @RequestBody MessageLog entityDetails) {
        return service.findById(id).map(existing -> {
            entityDetails.setId(id);
            return ResponseEntity.ok(service.save(entityDetails));
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping({ "/api/v1/message-logs/{id}", "/api/v1/messagelogs/{id}" })
    @Operation(summary = "Delete a message log entry")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    // ─── Webhook: called by WAJS service when a message is sent/received ──────

    /**
     * POST /api/v1/webhook/wa-log
     * Called by the WAJS Node.js service to record each send attempt.
     *
     * Body example:
     * {
     * "direction": "OUT",
     * "targetNumber": "628123456789",
     * "messageContent": "Hello!",
     * "status": "SENT", // SENT | FAILED | PENDING
     * "sourceLabel": "Manual Chat",
     * "errorReason": null // populated only if status = FAILED
     * }
     */
    @PostMapping("/api/v1/webhook/wa-log")
    @Operation(summary = "Webhook: WAJS reports a sent/received message")
    public ResponseEntity<MessageLog> receiveWebhook(@RequestBody Map<String, Object> payload) {
        String direction = (String) payload.getOrDefault("direction", "OUT");
        String targetNumber = (String) payload.getOrDefault("targetNumber", "unknown");
        String senderNumber = (String) payload.getOrDefault("senderNumber", null);
        String content = (String) payload.getOrDefault("messageContent", "");
        String status = (String) payload.getOrDefault("status", "SENT");
        String sourceLabel = (String) payload.getOrDefault("sourceLabel", "Manual Chat");
        String errorReason = (String) payload.getOrDefault("errorReason", null);
        String sessionId = resolveSessionId(payload, sourceLabel);
        Organization organization = resolveOrganization(sessionId, senderNumber);

        MessageLog saved = service.createFromWebhook(
                direction, targetNumber, senderNumber, content, status, sourceLabel, errorReason, organization);

        // Auto-Responder Logic for incoming messages
        if (organization != null && "IN".equalsIgnoreCase(direction) && content != null && !content.isEmpty()) {
            Optional<com.zelvira.wagateway.entity.AutoResponderRule> matchedRuleOpt =
                    autoResponderRuleService.findMatchingRule(content, organization);
            if (matchedRuleOpt.isPresent()) {
                com.zelvira.wagateway.entity.AutoResponderRule rule = matchedRuleOpt.get();
                String replyText = rule.getReplyMessage();
                String replyTo = targetNumber;
                System.out.println("DEBUG: Sending keyword auto-reply to " + replyTo + " via session " + sessionId);
                try {
                    if (rule.getMediaUrl() != null && !rule.getMediaUrl().isBlank()) {
                        wajsClientService.sendMedia(sessionId, replyTo, rule.getMediaUrl(), replyText);
                    } else {
                        wajsClientService.sendMessage(sessionId, replyTo, replyText);
                    }
                } catch (Exception e) {
                    System.err.println("Keyword Auto-reply error for session " + sessionId + ": " + e.getMessage());
                }
            } else {
                // Fallback to AI Assistant if enabled for this device session
                try {
                    String aiReply = aiService.generateResponseForMessage(sessionId, targetNumber, content);
                    if (aiReply != null && !aiReply.trim().isEmpty()) {
                        System.out.println(
                                "DEBUG: Sending AI auto-reply to " + targetNumber + " via session " + sessionId);
                        wajsClientService.sendMessage(sessionId, targetNumber, aiReply.trim());
                    }
                } catch (Exception e) {
                    System.err.println("AI Auto-reply error for session " + sessionId + ": " + e.getMessage());
                }
            }
        }

        return ResponseEntity.ok(saved);
    }

    /**
     * POST /api/v1/webhook/wa-incoming
     * Called by the WAJS Node.js service when an incoming message arrives.
     */
    @PostMapping("/api/v1/webhook/wa-incoming")
    @Operation(summary = "Webhook: WAJS reports an incoming message")
    public ResponseEntity<MessageLog> receiveIncoming(@RequestBody Map<String, Object> payload) {
        String from = (String) payload.getOrDefault("from", "unknown");
        String sender = (String) payload.getOrDefault("senderNumber", null);
        String content = (String) payload.getOrDefault("body", "");
        String sessionId = resolveSessionId(payload, null);
        Organization organization = resolveOrganization(sessionId, sender);

        MessageLog saved = service.createFromWebhook(
                "IN", from, sender, content, "RECEIVED", "Incoming", null, organization);

        return ResponseEntity.ok(saved);
    }

    private String resolveSessionId(Map<String, Object> payload, String sourceLabel) {
        Object value = payload.get("sessionId");
        if (value instanceof String sessionId && !sessionId.isBlank()) {
            return sessionId.trim();
        }
        if (sourceLabel != null && sourceLabel.contains("(") && sourceLabel.contains(")")) {
            int start = sourceLabel.indexOf('(') + 1;
            int end = sourceLabel.lastIndexOf(')');
            if (end > start) {
                return sourceLabel.substring(start, end).trim();
            }
        }
        return "default";
    }

    private Organization resolveOrganization(String sessionId, String senderNumber) {
        if (sessionId != null && !sessionId.isBlank() && !"default".equals(sessionId)) {
            Optional<com.zelvira.wagateway.entity.Device> dev = deviceService.findAnyBySessionId(sessionId);
            if (dev.isPresent() && dev.get().getOrganization() != null) {
                return dev.get().getOrganization();
            }
        }
        if (senderNumber != null && !senderNumber.isBlank()) {
            Optional<com.zelvira.wagateway.entity.Device> dev = deviceRepository.findFirstByPhoneNumber(senderNumber);
            if (dev.isPresent() && dev.get().getOrganization() != null) {
                return dev.get().getOrganization();
            }
        }
        return organizationRepository.findAll().stream().findFirst().orElse(null);
    }
}
