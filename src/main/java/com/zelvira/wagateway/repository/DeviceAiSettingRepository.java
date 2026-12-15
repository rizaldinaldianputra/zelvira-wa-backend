package com.zelvira.wagateway.repository;

import com.zelvira.wagateway.entity.DeviceAiSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DeviceAiSettingRepository extends JpaRepository<DeviceAiSetting, Long> {
    Optional<DeviceAiSetting> findByDeviceId(Long deviceId);

    Optional<DeviceAiSetting> findByDevice_SessionId(String sessionId);
}
