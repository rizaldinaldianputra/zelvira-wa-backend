package com.zelvira.wagateway.service;

import com.zelvira.wagateway.entity.Organization;
import com.zelvira.wagateway.entity.Role;
import com.zelvira.wagateway.entity.Tier;
import com.zelvira.wagateway.entity.User;
import com.zelvira.wagateway.repository.AutoResponderRuleRepository;
import com.zelvira.wagateway.repository.CampaignRepository;
import com.zelvira.wagateway.repository.ContactRepository;
import com.zelvira.wagateway.repository.DeviceRepository;
import com.zelvira.wagateway.repository.MessageLogRepository;
import com.zelvira.wagateway.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;

@Service
public class TierLimitService {

    @Autowired
    private CurrentUserService currentUserService;

    @Autowired
    private DeviceRepository deviceRepository;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private CampaignRepository campaignRepository;

    @Autowired
    private AutoResponderRuleRepository autoResponderRuleRepository;

    @Autowired
    private MessageLogRepository messageLogRepository;

    @Autowired
    private UserRepository userRepository;

    public void enforceDeviceLimit() {
        User user = currentUserService.getCurrentUser();
        Organization organization = requireLimitedOrganization(user);
        if (organization == null) {
            return;
        }
        enforceLimit("device", deviceRepository.countByOrganization(organization),
                limit(user.getTier().getMaxDevices(), user.getTier().getMaxConnects()));
    }

    public void enforceContactLimit() {
        User user = currentUserService.getCurrentUser();
        Organization organization = requireLimitedOrganization(user);
        if (organization == null) {
            return;
        }
        enforceLimit("contact", contactRepository.countByOrganization(organization), user.getTier().getMaxContacts());
    }

    public void enforceActiveCampaignLimit(boolean alreadyActive) {
        User user = currentUserService.getCurrentUser();
        Organization organization = requireLimitedOrganization(user);
        if (organization == null || alreadyActive) {
            return;
        }
        long activeCampaigns = campaignRepository.countByOrganizationAndStatusIn(
                organization,
                Arrays.asList("running", "RUNNING", "scheduled", "SCHEDULED"));
        enforceLimit("active campaign", activeCampaigns, user.getTier().getMaxActiveCampaigns());
    }

    public void enforceAutoResponderRuleLimit() {
        User user = currentUserService.getCurrentUser();
        Organization organization = requireLimitedOrganization(user);
        if (organization == null) {
            return;
        }
        enforceLimit("auto responder rule", autoResponderRuleRepository.countByOrganization(organization),
                user.getTier().getMaxAutoResponderRules());
    }

    public void enforceMonthlyMessageLimit(Organization organization, Tier tier) {
        Integer maxMessages = limit(tier != null ? tier.getMaxMessagesPerMonth() : null,
                tier != null ? tier.getMaxSends() : null);
        if (organization == null || isUnlimited(maxMessages)) {
            return;
        }

        LocalDate today = LocalDate.now();
        LocalDateTime start = today.withDayOfMonth(1).atStartOfDay();
        LocalDateTime end = start.plusMonths(1);
        long sentThisMonth = messageLogRepository.countByOrganizationAndDirectionAndStatusAndSentAtBetween(
                organization,
                "OUT",
                "SENT",
                start,
                end);
        enforceLimit("monthly message", sentThisMonth, maxMessages);
    }

    public void enforceMonthlyMessageLimit(Organization organization) {
        if (organization == null) {
            return;
        }
        userRepository.findFirstByOrganization(organization)
                .filter(user -> user.getRole() != Role.ROLE_SUPER_ADMIN)
                .ifPresent(user -> enforceMonthlyMessageLimit(organization, user.getTier()));
    }

    private Organization requireLimitedOrganization(User user) {
        if (user == null || user.getRole() == Role.ROLE_SUPER_ADMIN) {
            return null;
        }
        if (user.getTier() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User does not have an assigned tier.");
        }
        Organization organization = user.getOrganization();
        if (organization == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User does not belong to an organization.");
        }
        return organization;
    }

    private void enforceLimit(String resourceName, long currentUsage, Integer maxAllowed) {
        if (isUnlimited(maxAllowed)) {
            return;
        }
        if (currentUsage >= maxAllowed) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Tier limit reached for " + resourceName + ". Limit: " + maxAllowed);
        }
    }

    private boolean isUnlimited(Integer maxAllowed) {
        return maxAllowed == null || maxAllowed < 0;
    }

    private Integer limit(Integer primary, Integer legacyFallback) {
        return primary != null ? primary : legacyFallback;
    }
}
