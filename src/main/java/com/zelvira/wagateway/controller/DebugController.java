package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.entity.AutoResponderRule;
import com.zelvira.wagateway.service.AutoResponderRuleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
public class DebugController {
    @Autowired
    private AutoResponderRuleService service;

    @GetMapping("/debug-rules")
    public List<AutoResponderRule> getRules() {
        return service.getAllRules();
    }
}
