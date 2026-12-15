package com.zelvira.wagateway.repository;

import com.zelvira.wagateway.entity.CampaignLog;
import com.zelvira.wagateway.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CampaignLogRepository extends JpaRepository<CampaignLog, Long> {
    List<CampaignLog> findByCampaignIdAndOrganizationOrderByIdAsc(Long campaignId, Organization organization);

    Optional<CampaignLog> findByIdAndCampaignIdAndOrganization(Long id, Long campaignId, Organization organization);

    Optional<CampaignLog> findFirstByCampaignIdAndPhoneNumberAndOrganization(Long campaignId, String phoneNumber, Organization organization);
}
