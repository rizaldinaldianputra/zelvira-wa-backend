package com.zelvira.wagateway.service;

import com.zelvira.wagateway.entity.Device;
import com.zelvira.wagateway.entity.Organization;
import com.zelvira.wagateway.repository.DeviceAiSettingRepository;
import com.zelvira.wagateway.repository.DeviceRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class DeviceService {

    @Autowired
    private DeviceRepository deviceRepository;

    @Autowired
    private DeviceAiSettingRepository deviceAiSettingRepository;

    @Autowired
    private CurrentUserService currentUserService;

    @Autowired
    private TierLimitService tierLimitService;

    public List<Device> findAll() {
        return deviceRepository.findByOrganization(currentUserService.getCurrentOrganization());
    }

    public Optional<Device> findById(Long id) {
        return deviceRepository.findByIdAndOrganization(id, currentUserService.getCurrentOrganization());
    }

    public Optional<Device> findBySessionId(String sessionId) {
        return deviceRepository.findBySessionIdAndOrganization(sessionId, currentUserService.getCurrentOrganization());
    }

    public Optional<Device> findAnyBySessionId(String sessionId) {
        return deviceRepository.findBySessionId(sessionId);
    }

    public void syncDeviceFromEngine(String sessionId, String status, String phone) {
        try {
            Organization org = currentUserService.getCurrentOrganization();
            if (org == null)
                return;

            Optional<Device> opt = deviceRepository.findBySessionId(sessionId);
            if (opt.isPresent()) {
                Device dev = opt.get();
                boolean changed = false;
                if (status != null && !status.equals(dev.getStatus())) {
                    dev.setStatus(status);
                    changed = true;
                }
                if (phone != null && !phone.equals(dev.getPhoneNumber())) {
                    dev.setPhoneNumber(phone);
                    changed = true;
                }
                if (changed) {
                    deviceRepository.save(dev);
                }
            } else if ("READY".equalsIgnoreCase(status) || (phone != null && !phone.isEmpty())) {
                // Auto register ready session into current organization so it immediately
                // appears in the list!
                Device dev = new Device();
                dev.setName("WhatsApp " + (phone != null ? phone : sessionId));
                dev.setSessionId(sessionId);
                dev.setPhoneNumber(phone);
                dev.setStatus(status != null ? status : "READY");
                dev.setIsDefault(deviceRepository.countByOrganization(org) == 0);
                dev.setIsOtpSender(false);
                dev.setIsResender(false);
                dev.setCreatedAt(LocalDateTime.now());
                dev.setOrganization(org);
                deviceRepository.save(dev);
                System.out.println(
                        "[DEVICE-SYNC] Auto-registered session into database: " + sessionId + " (" + phone + ")");
            }
        } catch (Exception e) {
            System.err.println("Error syncing device " + sessionId + ": " + e.getMessage());
        }
    }

    public Device save(Device device) {
        if (device.getId() == null) {
            tierLimitService.enforceDeviceLimit();
        }
        if (device.getOrganization() == null) {
            device.setOrganization(currentUserService.getCurrentOrganization());
        }
        if (device.getCreatedAt() == null) {
            device.setCreatedAt(LocalDateTime.now());
        }
        if (device.getIsDefault() == null) {
            device.setIsDefault(false);
        }
        if (device.getIsOtpSender() == null) {
            device.setIsOtpSender(false);
        }
        if (device.getIsResender() == null) {
            device.setIsResender(false);
        }
        if (device.getStatus() == null) {
            device.setStatus("DISCONNECTED");
        }

        if (Boolean.TRUE.equals(device.getIsDefault())) {
            // Unset current default
            deviceRepository.findByIsDefaultTrueAndOrganization(device.getOrganization()).ifPresent(current -> {
                if (!current.getId().equals(device.getId())) {
                    current.setIsDefault(false);
                    deviceRepository.save(current);
                }
            });
        }

        if (Boolean.TRUE.equals(device.getIsOtpSender())) {
            // Unset current OTP sender (across all organizations for super admin)
            deviceRepository.findFirstByIsOtpSenderTrue().ifPresent(current -> {
                if (!current.getId().equals(device.getId())) {
                    current.setIsOtpSender(false);
                    deviceRepository.save(current);
                }
            });
        }

        return deviceRepository.save(device);
    }

    @Transactional
    public void deleteById(Long id) {
        findById(id).ifPresent(device -> {
            deviceAiSettingRepository.findByDeviceId(device.getId()).ifPresent(deviceAiSettingRepository::delete);
            deviceRepository.delete(device);
        });
    }
}
