package com.zelvira.wagateway.repository;

import com.zelvira.wagateway.entity.AutoResponderRule;
import com.zelvira.wagateway.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AutoResponderRuleRepository extends JpaRepository<AutoResponderRule, Long> {
    java.util.List<AutoResponderRule> findByOrganization(Organization organization);

    java.util.Optional<AutoResponderRule> findByIdAndOrganization(Long id, Organization organization);

    java.util.List<AutoResponderRule> findByOrganizationAndIsActiveTrue(Organization organization);

    long countByOrganization(Organization organization);
}
