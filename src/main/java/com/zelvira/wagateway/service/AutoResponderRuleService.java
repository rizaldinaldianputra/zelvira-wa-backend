package com.zelvira.wagateway.service;

import com.zelvira.wagateway.entity.AutoResponderRule;
import com.zelvira.wagateway.repository.AutoResponderRuleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class AutoResponderRuleService {

    @Autowired
    private AutoResponderRuleRepository repository;

    @Autowired
    private CurrentUserService currentUserService;

    @Autowired
    private TierLimitService tierLimitService;

    public List<AutoResponderRule> getAllRules() {
        return repository.findByOrganization(currentUserService.getCurrentOrganization());
    }

    public Optional<AutoResponderRule> getRuleById(Long id) {
        return repository.findByIdAndOrganization(id, currentUserService.getCurrentOrganization());
    }

    public AutoResponderRule createRule(AutoResponderRule rule) {
        tierLimitService.enforceAutoResponderRuleLimit();
        rule.setOrganization(currentUserService.getCurrentOrganization());
        return repository.save(rule);
    }

    public AutoResponderRule updateRule(Long id, AutoResponderRule ruleDetails) {
        return repository.findByIdAndOrganization(id, currentUserService.getCurrentOrganization()).map(rule -> {
            rule.setKeyword(ruleDetails.getKeyword());
            rule.setConditionType(ruleDetails.getConditionType());
            rule.setReplyMessage(ruleDetails.getReplyMessage());
            rule.setMediaUrl(ruleDetails.getMediaUrl());
            rule.setIsActive(ruleDetails.getIsActive());
            return repository.save(rule);
        }).orElseThrow(() -> new RuntimeException("Rule not found with id " + id));
    }

    public void deleteRule(Long id) {
        getRuleById(id).ifPresent(repository::delete);
    }

    public Optional<String> getAutoReply(String incomingMessage) {
        return getAutoReply(incomingMessage, currentUserService.getCurrentOrganization());
    }

    public Optional<String> getAutoReply(String incomingMessage,
            com.zelvira.wagateway.entity.Organization organization) {
        return findMatchingRule(incomingMessage, organization).map(AutoResponderRule::getReplyMessage);
    }

    public Optional<AutoResponderRule> findMatchingRule(String incomingMessage,
            com.zelvira.wagateway.entity.Organization organization) {
        System.out.println("DEBUG: AutoResponder Checking message: " + incomingMessage);
        if (incomingMessage == null || incomingMessage.trim().isEmpty()) {
            System.out.println("DEBUG: Message is empty, skipping.");
            return Optional.empty();
        }

        List<AutoResponderRule> activeRules = repository.findByOrganizationAndIsActiveTrue(organization);

        System.out.println("DEBUG: Active rules count: " + activeRules.size());

        for (AutoResponderRule rule : activeRules) {
            System.out.println(
                    "DEBUG: Checking rule keyword '" + rule.getKeyword() + "' type: " + rule.getConditionType());
            if ("EXACT".equalsIgnoreCase(rule.getConditionType())) {
                if (incomingMessage.trim().equalsIgnoreCase(rule.getKeyword().trim())) {
                    System.out.println("DEBUG: Match EXACT found!");
                    return Optional.of(rule);
                }
            } else if ("CONTAINS".equalsIgnoreCase(rule.getConditionType())) {
                if (incomingMessage.toLowerCase().contains(rule.getKeyword().toLowerCase().trim())) {
                    System.out.println("DEBUG: Match CONTAINS found!");
                    return Optional.of(rule);
                }
            } else if ("STARTS_WITH".equalsIgnoreCase(rule.getConditionType())) {
                if (incomingMessage.trim().toLowerCase().startsWith(rule.getKeyword().trim().toLowerCase())) {
                    System.out.println("DEBUG: Match STARTS_WITH found!");
                    return Optional.of(rule);
                }
            }
        }
        System.out.println("DEBUG: No match found.");
        return Optional.empty();
    }
}
