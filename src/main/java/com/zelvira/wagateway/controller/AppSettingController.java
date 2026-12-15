package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.entity.AppSetting;
import com.zelvira.wagateway.service.AppSettingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/settings")
@Tag(name = "AppSettings", description = "CRUD API for AppSetting")
public class AppSettingController {

    @Autowired
    private AppSettingService service;

    @GetMapping
    @Operation(summary = "Get all AppSettings")
    public List<AppSetting> getAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get AppSetting by ID")
    public ResponseEntity<AppSetting> getById(@PathVariable Long id) {
        return service.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @Operation(summary = "Create a new AppSetting")
    public AppSetting create(@RequestBody AppSetting entity) {
        return service.save(entity);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing AppSetting")
    public ResponseEntity<AppSetting> update(@PathVariable Long id, @RequestBody AppSetting entityDetails) {
        return service.findById(id).map(existing -> {
            entityDetails.setId(id);
            // In a real scenario, map fields carefully here. We just overwrite for now.
            AppSetting updated = service.save(entityDetails);
            return ResponseEntity.ok(updated);
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a AppSetting")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
