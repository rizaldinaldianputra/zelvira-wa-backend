package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.entity.Campaign;
import com.zelvira.wagateway.entity.CampaignLog;
import com.zelvira.wagateway.service.CampaignRunnerService;
import com.zelvira.wagateway.service.CampaignService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/campaigns")
@Tag(name = "Campaigns", description = "CRUD API for managing WhatsApp Broadcast Campaigns")
public class CampaignController {

    @Autowired
    private CampaignService campaignService;

    @Autowired
    private CampaignRunnerService campaignRunnerService;

    @GetMapping
    @Operation(summary = "Get all campaigns")
    public List<Campaign> getAllCampaigns() {
        return campaignService.getAllCampaigns();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get campaign by ID")
    public ResponseEntity<Campaign> getCampaignById(@PathVariable Long id) {
        return campaignService.getCampaignById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @Operation(summary = "Create a new campaign")
    public Campaign createCampaign(@RequestBody Campaign campaign) {
        campaign.setId(null);
        return campaignService.createCampaign(campaign);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing campaign")
    public ResponseEntity<Campaign> updateCampaign(@PathVariable Long id, @RequestBody Campaign campaignDetails) {
        try {
            Campaign updatedCampaign = campaignService.updateCampaign(id, campaignDetails);
            return ResponseEntity.ok(updatedCampaign);
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a campaign")
    public ResponseEntity<Void> deleteCampaign(@PathVariable Long id) {
        campaignService.deleteCampaign(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/logs")
    @Operation(summary = "Get per-recipient delivery logs for a campaign")
    public List<CampaignLog> getCampaignLogs(@PathVariable Long id) {
        return campaignRunnerService.getCampaignLogs(id);
    }

    @PostMapping("/{id}/logs/{logId}/resend")
    @Operation(summary = "Resend a failed/pending campaign log message")
    public ResponseEntity<CampaignLog> resendLog(@PathVariable Long id, @PathVariable Long logId) {
        return ResponseEntity.ok(campaignRunnerService.resendCampaignLog(id, logId));
    }

    @PostMapping("/{id}/resend-failed")
    @Operation(summary = "Resend all failed messages in a campaign")
    public ResponseEntity<Map<String, Object>> resendAllFailed(@PathVariable Long id) {
        return ResponseEntity.ok(campaignRunnerService.resendAllFailed(id));
    }
}
