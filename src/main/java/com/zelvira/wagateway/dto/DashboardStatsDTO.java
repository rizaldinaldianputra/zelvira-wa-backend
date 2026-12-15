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

    @Data
    public static class CampaignSummaryDTO {
        private String id;
        private String name;
        private int sent;
        private int total;
        private String status;
        private String type;
    }
}
