package com.zelvira.wagateway.repository;

import com.zelvira.wagateway.entity.Device;
import com.zelvira.wagateway.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DeviceRepository extends JpaRepository<Device, Long> {
    Optional<Device> findBySessionId(String sessionId);

    Optional<Device> findByIsDefaultTrue();

    Optional<Device> findBySessionIdAndOrganization(String sessionId, Organization organization);

    Optional<Device> findByIsDefaultTrueAndOrganization(Organization organization);

    Optional<Device> findByIdAndOrganization(Long id, Organization organization);

    Optional<Device> findFirstByIsOtpSenderTrue();

    Optional<Device> findFirstByPhoneNumber(String phoneNumber);

    java.util.List<Device> findByOrganization(Organization organization);

    long countByOrganization(Organization organization);
}
