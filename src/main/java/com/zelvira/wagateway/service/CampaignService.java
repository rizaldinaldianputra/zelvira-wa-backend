package com.zelvira.wagateway.service;

import com.zelvira.wagateway.entity.Campaign;
import com.zelvira.wagateway.repository.CampaignRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class CampaignService {

    @Autowired
    private CampaignRepository campaignRepository;

    @Autowired
    private CampaignRunnerService campaignRunnerService;

    @Autowired
    private CurrentUserService currentUserService;

    @Autowired
    private TierLimitService tierLimitService;

    public List<Campaign> getAllCampaigns() {
        return campaignRepository.findByOrganization(currentUserService.getCurrentOrganization());
    }

    public Optional<Campaign> getCampaignById(Long id) {
        return campaignRepository.findByIdAndOrganization(id, currentUserService.getCurrentOrganization());
    }

    public Campaign createCampaign(Campaign campaign) {
        if (isActive(campaign.getStatus())) {
            tierLimitService.enforceActiveCampaignLimit(false);
        }
        campaign.setOrganization(currentUserService.getCurrentOrganization());
        Campaign saved = campaignRepository.save(campaign);
        if ("running".equals(saved.getStatus())) {
            campaignRunnerService.runCampaign(saved.getId());
        }
        return saved;
    }

    public Campaign updateCampaign(Long id, Campaign campaignDetails) {
        return campaignRepository.findByIdAndOrganization(id, currentUserService.getCurrentOrganization())
                .map(campaign -> {
                    boolean alreadyActive = isActive(campaign.getStatus());
                    if (campaignDetails.getName() != null) {
                        campaign.setName(campaignDetails.getName());
                    }
                    if (campaignDetails.getTargetType() != null) {
                        campaign.setTargetType(campaignDetails.getTargetType());
                    }
                    if (campaignDetails.getMessageTemplate() != null) {
                        campaign.setMessageTemplate(campaignDetails.getMessageTemplate());
                    }
                    if (campaignDetails.getMediaUrl() != null) {
                        campaign.setMediaUrl(campaignDetails.getMediaUrl());
                    }
                    if (campaignDetails.getMinDelaySeconds() != null) {
                        campaign.setMinDelaySeconds(campaignDetails.getMinDelaySeconds());
                    }
                    if (campaignDetails.getMaxDelaySeconds() != null) {
                        campaign.setMaxDelaySeconds(campaignDetails.getMaxDelaySeconds());
                    }
                    if (campaignDetails.getBatchSize() != null) {
                        campaign.setBatchSize(campaignDetails.getBatchSize());
                    }
                    if (campaignDetails.getBatchRestSeconds() != null) {
                        campaign.setBatchRestSeconds(campaignDetails.getBatchRestSeconds());
                    }
                    if (campaignDetails.getStatus() != null) {
                        if (isActive(campaignDetails.getStatus())) {
                            tierLimitService.enforceActiveCampaignLimit(alreadyActive);
                        }
                        campaign.setStatus(campaignDetails.getStatus());
                    }
                    Campaign saved = campaignRepository.save(campaign);
                    if ("running".equals(saved.getStatus())) {
                        campaignRunnerService.runCampaign(saved.getId());
                    }
                    return saved;
                }).orElseThrow(() -> new RuntimeException("Campaign not found with id " + id));
    }

    public void deleteCampaign(Long id) {
        getCampaignById(id).ifPresent(campaignRepository::delete);
    }

    private boolean isActive(String status) {
        return "running".equalsIgnoreCase(status) || "scheduled".equalsIgnoreCase(status);
    }
}
