package com.zelvira.wagateway.dto;

import lombok.Data;
import java.util.List;

@Data
public class DashboardStatsDTO {
    private long totalContacts;
    private long totalCampaigns;
    private long messagesSentToday;
    private long failedMessages;
    private long activeSchedules;
    private String waStatus;
    private List<CampaignSummaryDTO> recentCampaigns;
    private TierQuotaDTO tierQuota;

    @Data
    public static class CampaignSummaryDTO {
        private String id;
        private String name;
        private int sent;
        private int total;
        private String status;
        private String type;
    }

    @Data
    public static class TierQuotaDTO {
        private String tierName;
        private boolean unlimited;
        private long usedMessagesThisMonth;
        private Integer maxMessagesPerMonth;
        private long usedContacts;
        private Integer maxContacts;
        private long usedDevices;
        private Integer maxDevices;
        private long usedActiveCampaigns;
        private Integer maxActiveCampaigns;
        private long usedAutoResponderRules;
        private Integer maxAutoResponderRules;
    }
}
