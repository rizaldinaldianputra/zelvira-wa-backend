package com.zelvira.wagateway.service;

import com.zelvira.wagateway.entity.Campaign;
import com.zelvira.wagateway.entity.Contact;
import com.zelvira.wagateway.entity.ContactGroup;
import com.zelvira.wagateway.entity.Device;
import com.zelvira.wagateway.entity.Organization;
import com.zelvira.wagateway.repository.CampaignRepository;
import com.zelvira.wagateway.repository.ContactGroupRepository;
import com.zelvira.wagateway.repository.ContactRepository;
import com.zelvira.wagateway.repository.DeviceRepository;
import com.zelvira.wagateway.util.SpintaxParser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CampaignRunnerService {

    @Autowired
    private CampaignRepository campaignRepository;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private ContactGroupRepository contactGroupRepository;

    @Autowired
    private DeviceRepository deviceRepository;

    @Autowired
    private WajsClientService wajsClientService;

    @Autowired
    private TierLimitService tierLimitService;

    @Async
    public void runCampaign(Long campaignId) {
        Campaign campaign = campaignRepository.findById(campaignId).orElse(null);
        if (campaign == null || !"running".equals(campaign.getStatus())) {
            return;
        }
        Organization organization = campaign.getOrganization();
        if (organization == null) {
            return;
        }

        // Determine targets
        List<Contact> targets;
        if ("all".equalsIgnoreCase(campaign.getTargetType())) {
            targets = contactRepository.findByOrganization(organization);
        } else {
            try {
                Long groupId = Long.parseLong(campaign.getTargetType());
                ContactGroup group = contactGroupRepository.findByIdAndOrganization(groupId, organization).orElse(null);
                if (group != null) {
                    targets = contactRepository.findByGroupNameAndOrganization(group.getName(), organization);
                } else {
                    targets = List.of();
                }
            } catch (NumberFormatException e) {
                targets = contactRepository.findByGroupNameAndOrganization(campaign.getTargetType(), organization);
            }
        }

        // Update total count
        campaign.setTotalCount(targets.size());
        campaign.setSentCount(campaign.getSentCount() == null ? 0 : campaign.getSentCount());
        campaignRepository.save(campaign);

        // Determine Device
        String sessionId = "session-1"; // fallback default
        if (campaign.getDeviceId() != null) {
            Device dev = deviceRepository.findByIdAndOrganization(campaign.getDeviceId(), organization).orElse(null);
            if (dev != null)
                sessionId = dev.getSessionId();
        } else {
            Device defaultDev = deviceRepository.findByIsDefaultTrueAndOrganization(organization).orElse(null);
            if (defaultDev != null)
                sessionId = defaultDev.getSessionId();
        }

        for (Contact contact : targets) {
            // Check if status is paused or deleted
            Campaign currentStatus = campaignRepository.findById(campaignId).orElse(null);
            if (currentStatus == null || !"running".equals(currentStatus.getStatus())) {
                System.out.println("Campaign " + campaignId + " stopped or paused.");
                break;
            }

            // Prepare message
            String text = campaign.getMessageTemplate();
            text = text.replace("{{name}}", contact.getName() != null ? contact.getName() : "");
            text = text.replace("{{phone}}", contact.getPhoneNumber() != null ? contact.getPhoneNumber() : "");

            // Parse spintax
            text = SpintaxParser.parse(text);

            try {
                tierLimitService.enforceMonthlyMessageLimit(organization);
                System.out.println("Sending campaign " + campaignId + " message to " + contact.getPhoneNumber());
                if (campaign.getMediaUrl() != null && !campaign.getMediaUrl().isBlank()) {
                    wajsClientService.sendMedia(sessionId, contact.getPhoneNumber(), campaign.getMediaUrl(), text);
                } else {
                    wajsClientService.sendMessage(sessionId, contact.getPhoneNumber(), text);
                }

                // Increment sent count
                Integer currentSent = campaign.getSentCount();
                campaign.setSentCount((currentSent == null ? 0 : currentSent) + 1);
                campaignRepository.save(campaign);

                // Delay 5 seconds to prevent ban
                Thread.sleep(5000);
            } catch (Exception e) {
                System.err.println("Failed to send message in campaign " + campaignId + ": " + e.getMessage());
            }
        }

        // Mark completed if it wasn't paused
        Campaign finalStatus = campaignRepository.findById(campaignId).orElse(null);
        if (finalStatus != null && "running".equals(finalStatus.getStatus())) {
            int sent = finalStatus.getSentCount() == null ? 0 : finalStatus.getSentCount();
            int total = finalStatus.getTotalCount() == null ? 0 : finalStatus.getTotalCount();
            if (sent >= total) {
                finalStatus.setStatus("completed");
                campaignRepository.save(finalStatus);
            }
        }
    }
}
