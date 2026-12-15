package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.dto.DashboardStatsDTO;
import com.zelvira.wagateway.entity.Campaign;
import com.zelvira.wagateway.entity.Device;
import com.zelvira.wagateway.entity.MessageLog;
import com.zelvira.wagateway.entity.Organization;
import com.zelvira.wagateway.repository.CampaignRepository;
import com.zelvira.wagateway.repository.ContactRepository;
import com.zelvira.wagateway.repository.DeviceRepository;
import com.zelvira.wagateway.repository.MessageLogRepository;
import com.zelvira.wagateway.service.CurrentUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/dashboard")
@Tag(name = "Dashboard", description = "Aggregated dashboard statistics")
public class DashboardController {

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private CampaignRepository campaignRepository;

    @Autowired
    private MessageLogRepository messageLogRepository;

    @Autowired
    private DeviceRepository deviceRepository;

    @Autowired
    private CurrentUserService currentUserService;

    @GetMapping("/stats")
    @Operation(summary = "Get overall dashboard stats")
    public DashboardStatsDTO getDashboardStats() {
        DashboardStatsDTO stats = new DashboardStatsDTO();
        Organization organization = currentUserService.getCurrentOrganization();

        stats.setTotalContacts(contactRepository.countByOrganization(organization));

        List<Campaign> allCampaigns = campaignRepository.findByOrganization(organization);
        stats.setTotalCampaigns(allCampaigns.size());

        long activeSchedules = allCampaigns.stream()
                .filter(c -> "SCHEDULED".equalsIgnoreCase(c.getStatus()) || "RUNNING".equalsIgnoreCase(c.getStatus()))
                .count();
        stats.setActiveSchedules(activeSchedules);

        List<DashboardStatsDTO.CampaignSummaryDTO> recent = allCampaigns.stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .limit(5)
                .map(c -> {
                    DashboardStatsDTO.CampaignSummaryDTO dto = new DashboardStatsDTO.CampaignSummaryDTO();
                    dto.setId(String.valueOf(c.getId()));
                    dto.setName(c.getName());
                    dto.setSent(c.getSentCount() != null ? c.getSentCount() : 0);
                    dto.setTotal(c.getTotalCount() != null ? c.getTotalCount() : 0);
                    dto.setStatus(c.getStatus() != null ? c.getStatus().toLowerCase() : "");
                    dto.setType(c.getTargetType() != null ? c.getTargetType() : "Unknown");
                    return dto;
                })
                .collect(Collectors.toList());
        stats.setRecentCampaigns(recent);

        List<MessageLog> allLogs = messageLogRepository.findByOrganizationOrderBySentAtDesc(organization);
        LocalDate today = LocalDate.now();

        long sentToday = 0;
        long failedMessages = 0;

        for (MessageLog log : allLogs) {
            if ("FAILED".equalsIgnoreCase(log.getStatus())) {
                failedMessages++;
            }
            if ("SENT".equalsIgnoreCase(log.getStatus())) {
                if (log.getSentAt() != null && log.getSentAt().toLocalDate().isEqual(today)) {
                    sentToday++;
                } else if (log.getCreatedAt() != null && log.getCreatedAt().toLocalDate().isEqual(today)) {
                    sentToday++;
                }
            }
        }
        stats.setMessagesSentToday(sentToday);
        stats.setFailedMessages(failedMessages);

        List<Device> devices = deviceRepository.findByOrganization(organization);
        boolean isConnected = devices.stream().anyMatch(
                d -> "CONNECTED".equalsIgnoreCase(d.getStatus()) || (d.getIsDefault() != null && d.getIsDefault()));
        stats.setWaStatus(isConnected ? "connected" : "disconnected");

        return stats;
    }
}
