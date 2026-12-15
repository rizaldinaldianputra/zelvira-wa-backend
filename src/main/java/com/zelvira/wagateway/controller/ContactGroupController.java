package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.entity.ContactGroup;
import com.zelvira.wagateway.service.ContactGroupService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({ "/api/v1/contactgroups", "/api/v1/contact-groups" })
@Tag(name = "ContactGroups", description = "CRUD API for ContactGroup")
public class ContactGroupController {

    @Autowired
    private ContactGroupService service;

    @GetMapping
    @Operation(summary = "Get all ContactGroups")
    public List<ContactGroup> getAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get ContactGroup by ID")
    public ResponseEntity<ContactGroup> getById(@PathVariable Long id) {
        return service.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @Operation(summary = "Create a new ContactGroup")
    public ContactGroup create(@RequestBody ContactGroup entity) {
        return service.save(entity);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing ContactGroup")
    public ResponseEntity<ContactGroup> update(@PathVariable Long id, @RequestBody ContactGroup entityDetails) {
        return service.findById(id).map(existing -> {
            if (entityDetails.getName() != null)
                existing.setName(entityDetails.getName());
            if (entityDetails.getDescription() != null)
                existing.setDescription(entityDetails.getDescription());
            if (entityDetails.getIsActive() != null)
                existing.setIsActive(entityDetails.getIsActive());
            ContactGroup updated = service.save(existing);
            return ResponseEntity.ok(updated);
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a ContactGroup")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/members")
    @Operation(summary = "Assign/update contacts belonging to this group")
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> updateMembers(@PathVariable Long id, @RequestBody java.util.Map<String, Object> body) {
        Object rawIds = body.get("contactIds");
        List<Long> contactIds = new java.util.ArrayList<>();
        if (rawIds instanceof List<?> list) {
            for (Object item : list) {
                if (item != null) {
                    contactIds.add(Long.valueOf(item.toString()));
                }
            }
        }
        return ResponseEntity.ok(service.updateGroupMembers(id, contactIds));
    }
}
