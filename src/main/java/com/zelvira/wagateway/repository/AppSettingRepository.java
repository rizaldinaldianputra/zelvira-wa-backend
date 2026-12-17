package com.zelvira.wagateway.repository;

import com.zelvira.wagateway.entity.AppSetting;
import com.zelvira.wagateway.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AppSettingRepository extends JpaRepository<AppSetting, Long> {
    java.util.List<AppSetting> findByOrganization(Organization organization);

    java.util.Optional<AppSetting> findByIdAndOrganization(Long id, Organization organization);

    java.util.Optional<AppSetting> findFirstBySettingKeyAndOrganizationIsNull(String settingKey);
}
