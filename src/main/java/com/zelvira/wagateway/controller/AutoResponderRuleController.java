package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.entity.AutoResponderRule;
import com.zelvira.wagateway.service.AutoResponderRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/auto-responder-rules")
@Tag(name = "Auto Responder", description = "CRUD API for managing Auto-Responder Rules")
public class AutoResponderRuleController {

    @Autowired
    private AutoResponderRuleService ruleService;

    @GetMapping
    @Operation(summary = "Get all auto-responder rules")
    public List<AutoResponderRule> getAllRules() {
        return ruleService.getAllRules();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get rule by ID")
    public ResponseEntity<AutoResponderRule> getRuleById(@PathVariable Long id) {
        return ruleService.getRuleById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @Operation(summary = "Create a new auto-responder rule")
    public AutoResponderRule createRule(@RequestBody AutoResponderRule rule) {
        rule.setId(null);
        return ruleService.createRule(rule);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing auto-responder rule")
    public ResponseEntity<AutoResponderRule> updateRule(@PathVariable Long id,
            @RequestBody AutoResponderRule ruleDetails) {
        try {
            AutoResponderRule updatedRule = ruleService.updateRule(id, ruleDetails);
            return ResponseEntity.ok(updatedRule);
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an auto-responder rule")
    public ResponseEntity<Void> deleteRule(@PathVariable Long id) {
        ruleService.deleteRule(id);
        return ResponseEntity.noContent().build();
    }
}
