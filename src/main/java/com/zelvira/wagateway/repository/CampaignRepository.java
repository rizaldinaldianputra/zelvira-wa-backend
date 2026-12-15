package com.zelvira.wagateway.repository;

import com.zelvira.wagateway.entity.Campaign;
import com.zelvira.wagateway.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CampaignRepository extends JpaRepository<Campaign, Long> {
    java.util.List<Campaign> findByOrganization(Organization organization);

    java.util.Optional<Campaign> findByIdAndOrganization(Long id, Organization organization);

    long countByOrganizationAndStatusIn(Organization organization, java.util.Collection<String> statuses);
}
