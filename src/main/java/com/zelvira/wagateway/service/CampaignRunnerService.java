package com.zelvira.wagateway.service;

import com.zelvira.wagateway.entity.Campaign;
import com.zelvira.wagateway.entity.CampaignLog;
import com.zelvira.wagateway.entity.Contact;
import com.zelvira.wagateway.entity.ContactGroup;
import com.zelvira.wagateway.entity.Device;
import com.zelvira.wagateway.entity.Organization;
import com.zelvira.wagateway.repository.CampaignLogRepository;
import com.zelvira.wagateway.repository.CampaignRepository;
import com.zelvira.wagateway.repository.ContactGroupRepository;
import com.zelvira.wagateway.repository.ContactRepository;
import com.zelvira.wagateway.repository.DeviceRepository;
import com.zelvira.wagateway.util.SpintaxParser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class CampaignRunnerService {

    @Autowired
    private CampaignRepository campaignRepository;

    @Autowired
    private CampaignLogRepository campaignLogRepository;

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

    @Autowired
    private CurrentUserService currentUserService;

    private String resolveSessionId(Campaign campaign, Organization organization) {
        if (campaign.getDeviceId() != null) {
            Device dev = deviceRepository.findByIdAndOrganization(campaign.getDeviceId(), organization).orElse(null);
            if (dev != null && dev.getSessionId() != null) {
                return dev.getSessionId();
            }
        }
        Device defaultDev = deviceRepository.findByIsDefaultTrueAndOrganization(organization).orElse(null);
        if (defaultDev != null && defaultDev.getSessionId() != null) {
            return defaultDev.getSessionId();
        }
        List<Device> orgDevices = deviceRepository.findByOrganization(organization);
        for (Device d : orgDevices) {
            if ("connected".equalsIgnoreCase(d.getStatus()) && d.getSessionId() != null) {
                return d.getSessionId();
            }
        }
        return !orgDevices.isEmpty() && orgDevices.get(0).getSessionId() != null
                ? orgDevices.get(0).getSessionId()
                : "session-1";
    }

    private String buildPersonalizedText(Campaign campaign, String name, String phone) {
        String text = campaign.getMessageTemplate() != null ? campaign.getMessageTemplate() : "";
        text = text.replace("{{name}}", name != null ? name : "");
        text = text.replace("{{phone}}", phone != null ? phone : "");
        return SpintaxParser.parse(text);
    }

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

        // Pre-populate pending logs so recipients are visible in detail modal
        List<CampaignLog> logsToProcess = new ArrayList<>();
        for (Contact contact : targets) {
            String phone = contact.getPhoneNumber();
            if (phone == null || phone.isBlank()) continue;
            CampaignLog log = campaignLogRepository
                    .findFirstByCampaignIdAndPhoneNumberAndOrganization(campaignId, phone, organization)
                    .orElseGet(() -> {
                        CampaignLog created = new CampaignLog();
                        created.setCampaignId(campaignId);
                        created.setContactId(contact.getId());
                        created.setContactName(contact.getName());
                        created.setPhoneNumber(phone);
                        created.setStatus("PENDING");
                        created.setOrganization(organization);
                        return campaignLogRepository.save(created);
                    });
            logsToProcess.add(log);
        }

        String sessionId = resolveSessionId(campaign, organization);

        for (CampaignLog log : logsToProcess) {
            if ("SENT".equalsIgnoreCase(log.getStatus())) {
                continue;
            }

            // Check if status is paused or deleted
            Campaign currentStatus = campaignRepository.findById(campaignId).orElse(null);
            if (currentStatus == null || !"running".equals(currentStatus.getStatus())) {
                System.out.println("Campaign " + campaignId + " stopped or paused.");
                break;
            }

            String text = buildPersonalizedText(campaign, log.getContactName(), log.getPhoneNumber());
            log.setMessageText(text);

            try {
                tierLimitService.enforceMonthlyMessageLimit(organization);
                System.out.println("Sending campaign " + campaignId + " message to " + log.getPhoneNumber());
                if (campaign.getMediaUrl() != null && !campaign.getMediaUrl().isBlank()) {
                    wajsClientService.sendMedia(sessionId, log.getPhoneNumber(), campaign.getMediaUrl(), text);
                } else {
                    wajsClientService.sendMessage(sessionId, log.getPhoneNumber(), text);
                }

                log.setStatus("SENT");
                log.setErrorMessage(null);
                log.setSentAt(LocalDateTime.now());
                campaignLogRepository.save(log);

                Integer currentSent = currentStatus.getSentCount();
                currentStatus.setSentCount((currentSent == null ? 0 : currentSent) + 1);
                campaignRepository.save(currentStatus);

                // Delay 5 seconds to prevent ban
                Thread.sleep(5000);
            } catch (Exception e) {
                System.err.println("Failed to send message in campaign " + campaignId + ": " + e.getMessage());
                log.setStatus("FAILED");
                log.setErrorMessage(e.getMessage());
                campaignLogRepository.save(log);
            }
        }

        // Mark completed if it wasn't paused
        Campaign finalStatus = campaignRepository.findById(campaignId).orElse(null);
        if (finalStatus != null && "running".equals(finalStatus.getStatus())) {
            finalStatus.setStatus("completed");
            campaignRepository.save(finalStatus);
        }
    }

    public List<CampaignLog> getCampaignLogs(Long campaignId) {
        Organization org = currentUserService.getCurrentOrganization();
        return campaignLogRepository.findByCampaignIdAndOrganizationOrderByIdAsc(campaignId, org);
    }

    public CampaignLog resendCampaignLog(Long campaignId, Long logId) {
        Organization org = currentUserService.getCurrentOrganization();
        Campaign campaign = campaignRepository.findByIdAndOrganization(campaignId, org)
                .orElseThrow(() -> new RuntimeException("Campaign not found"));
        CampaignLog log = campaignLogRepository.findByIdAndCampaignIdAndOrganization(logId, campaignId, org)
                .orElseThrow(() -> new RuntimeException("Campaign log not found"));

        boolean wasAlreadySent = "SENT".equalsIgnoreCase(log.getStatus());
        String sessionId = resolveSessionId(campaign, org);
        String text = buildPersonalizedText(campaign, log.getContactName(), log.getPhoneNumber());
        log.setMessageText(text);

        try {
            tierLimitService.enforceMonthlyMessageLimit(org);
            if (campaign.getMediaUrl() != null && !campaign.getMediaUrl().isBlank()) {
                wajsClientService.sendMedia(sessionId, log.getPhoneNumber(), campaign.getMediaUrl(), text);
            } else {
                wajsClientService.sendMessage(sessionId, log.getPhoneNumber(), text);
            }
            log.setStatus("SENT");
            log.setErrorMessage(null);
            log.setSentAt(LocalDateTime.now());
            campaignLogRepository.save(log);

            if (!wasAlreadySent) {
                int currentSent = campaign.getSentCount() == null ? 0 : campaign.getSentCount();
                campaign.setSentCount(currentSent + 1);
                campaignRepository.save(campaign);
            }
        } catch (Exception e) {
            log.setStatus("FAILED");
            log.setErrorMessage(e.getMessage());
            campaignLogRepository.save(log);
        }
        return log;
    }

    public Map<String, Object> resendAllFailed(Long campaignId) {
        Organization org = currentUserService.getCurrentOrganization();
        List<CampaignLog> logs = campaignLogRepository.findByCampaignIdAndOrganizationOrderByIdAsc(campaignId, org);
        int attempted = 0;
        int succeeded = 0;
        int failed = 0;
        for (CampaignLog log : logs) {
            if ("FAILED".equalsIgnoreCase(log.getStatus())) {
                attempted++;
                CampaignLog updated = resendCampaignLog(campaignId, log.getId());
                if ("SENT".equalsIgnoreCase(updated.getStatus())) {
                    succeeded++;
                } else {
                    failed++;
                }
            }
        }
        return Map.of(
                "attempted", attempted,
                "succeeded", succeeded,
                "failed", failed
        );
    }
}
