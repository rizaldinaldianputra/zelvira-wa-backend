package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.entity.Contact;
import com.zelvira.wagateway.service.ContactService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({ "/api/v1/contacts", "/api/v1/contact" })
@Tag(name = "Contacts", description = "CRUD API for Contact")
public class ContactController {

    @Autowired
    private ContactService service;

    @GetMapping
    @Operation(summary = "Get all Contacts")
    public List<Contact> getAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get Contact by ID")
    public ResponseEntity<Contact> getById(@PathVariable Long id) {
        return service.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @Operation(summary = "Create a new Contact")
    public Contact create(@RequestBody Contact entity) {
        entity.setId(null);
        return service.save(entity);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing Contact")
    public ResponseEntity<Contact> update(@PathVariable Long id, @RequestBody Contact entityDetails) {
        return service.findById(id).map(existing -> {
            if (entityDetails.getName() != null)
                existing.setName(entityDetails.getName());
            if (entityDetails.getPhoneNumber() != null)
                existing.setPhoneNumber(entityDetails.getPhoneNumber());
            if (entityDetails.getEmail() != null)
                existing.setEmail(entityDetails.getEmail());
            if (entityDetails.getGroupName() != null)
                existing.setGroupName(entityDetails.getGroupName());
            Contact updated = service.save(existing);
            return ResponseEntity.ok(updated);
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a Contact")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/sync")
    @Operation(summary = "Sync contacts from connected WhatsApp device")
    public ResponseEntity<?> syncFromWhatsApp(@RequestParam(required = false) String sessionId) {
        try {
            return ResponseEntity.ok(service.triggerManualSync(sessionId));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(java.util.Map.of("status", "error", "message", e.getMessage()));
        }
    }
}
