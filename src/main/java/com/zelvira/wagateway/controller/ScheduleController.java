package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.entity.Schedule;
import com.zelvira.wagateway.service.ScheduleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/schedules")
@Tag(name = "Schedules", description = "CRUD API for Schedule")
public class ScheduleController {

    @Autowired
    private ScheduleService service;

    @GetMapping
    @Operation(summary = "Get all Schedules")
    public List<Schedule> getAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get Schedule by ID")
    public ResponseEntity<Schedule> getById(@PathVariable Long id) {
        return service.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @Operation(summary = "Create a new Schedule")
    public Schedule create(@RequestBody Schedule entity) {
        return service.save(entity);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing Schedule")
    public ResponseEntity<Schedule> update(@PathVariable Long id, @RequestBody Schedule entityDetails) {
        return service.findById(id).map(existing -> {
            entityDetails.setId(id);
            // In a real scenario, map fields carefully here. We just overwrite for now.
            Schedule updated = service.save(entityDetails);
            return ResponseEntity.ok(updated);
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a Schedule")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
