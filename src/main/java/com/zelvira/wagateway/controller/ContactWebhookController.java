package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.service.ContactService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@Tag(name = "Contacts Webhook", description = "WAJS contact sync webhook")
public class ContactWebhookController {

    @Autowired
    private ContactService contactService;

    @PostMapping("/api/v1/webhook/wa-contacts-sync")
    @Operation(summary = "Webhook: WAJS reports synced WhatsApp contacts on ready")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> receiveSyncedContacts(@RequestBody Map<String, Object> payload) {
        String sessionId = payload.get("sessionId") != null ? payload.get("sessionId").toString() : null;
        List<Map<String, String>> contacts = (List<Map<String, String>>) payload.get("contacts");
        Map<String, Object> summary = contactService.syncContactsFromWebhook(sessionId, contacts);
        return ResponseEntity.ok(summary);
    }
}
