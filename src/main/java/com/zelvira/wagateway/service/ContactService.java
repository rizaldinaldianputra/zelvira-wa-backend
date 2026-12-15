package com.zelvira.wagateway.service;

import com.zelvira.wagateway.entity.Contact;
import com.zelvira.wagateway.entity.Device;
import com.zelvira.wagateway.entity.Organization;
import com.zelvira.wagateway.entity.Role;
import com.zelvira.wagateway.entity.Tier;
import com.zelvira.wagateway.entity.User;
import com.zelvira.wagateway.repository.ContactRepository;
import com.zelvira.wagateway.repository.DeviceRepository;
import com.zelvira.wagateway.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class ContactService {

    @Autowired
    private ContactRepository repository;

    @Autowired
    private DeviceRepository deviceRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CurrentUserService currentUserService;

    @Autowired
    private TierLimitService tierLimitService;

    @Value("${wajs.api.url:http://localhost:3001}")
    private String wajsUrl;

    private final RestTemplate restTemplate = new RestTemplate();

    public List<Contact> findAll() {
        return repository.findByOrganization(currentUserService.getCurrentOrganization());
    }

    public Optional<Contact> findById(Long id) {
        return repository.findByIdAndOrganization(id, currentUserService.getCurrentOrganization());
    }

    public Contact save(Contact entity) {
        if (entity.getId() == null) {
            tierLimitService.enforceContactLimit();
        }
        entity.setOrganization(currentUserService.getCurrentOrganization());
        return repository.save(entity);
    }

    public void deleteById(Long id) {
        findById(id).ifPresent(repository::delete);
    }

    private String normalizePhone(String raw) {
        if (raw == null) return "";
        String digits = raw.replaceAll("\\D", "");
        if (digits.startsWith("0")) {
            digits = "62" + digits.substring(1);
        }
        return digits;
    }

    public Map<String, Object> syncContactsFromWebhook(String sessionId, List<Map<String, String>> rawContacts) {
        Map<String, Object> result = new HashMap<>();
        if (sessionId == null || sessionId.isBlank() || rawContacts == null) {
            result.put("added", 0);
            result.put("updated", 0);
            result.put("skippedLimit", 0);
            return result;
        }

        Optional<Device> deviceOpt = deviceRepository.findBySessionId(sessionId);
        if (deviceOpt.isEmpty() || deviceOpt.get().getOrganization() == null) {
            result.put("added", 0);
            result.put("updated", 0);
            result.put("skippedLimit", 0);
            result.put("message", "Device/organization not found for session " + sessionId);
            return result;
        }

        Organization organization = deviceOpt.get().getOrganization();
        List<Contact> existingContacts = repository.findByOrganization(organization);
        Map<String, Contact> byNormPhone = new HashMap<>();
        for (Contact c : existingContacts) {
            String norm = normalizePhone(c.getPhoneNumber());
            if (!norm.isEmpty()) {
                byNormPhone.putIfAbsent(norm, c);
            }
        }

        Integer maxContacts = null;
        Optional<User> ownerOpt = userRepository.findFirstByOrganization(organization);
        if (ownerOpt.isPresent()) {
            User owner = ownerOpt.get();
            if (owner.getRole() != Role.ROLE_SUPER_ADMIN && owner.getTier() != null) {
                Tier tier = owner.getTier();
                if (tier.getMaxContacts() != null && tier.getMaxContacts() > 0) {
                    maxContacts = tier.getMaxContacts();
                }
            }
        }

        int currentCount = existingContacts.size();
        int added = 0;
        int updated = 0;
        int skippedLimit = 0;

        for (Map<String, String> item : rawContacts) {
            String rawPhone = item.get("phoneNumber");
            String normPhone = normalizePhone(rawPhone);
            if (normPhone.isEmpty()) continue;

            String incomingName = item.get("name");
            String cleanName = (incomingName != null && !incomingName.trim().isEmpty())
                    ? incomingName.trim()
                    : normPhone;

            Contact existing = byNormPhone.get(normPhone);
            if (existing != null) {
                String oldName = existing.getName() != null ? existing.getName().trim() : "";
                if ((oldName.isEmpty() || oldName.equals(existing.getPhoneNumber()) || oldName.equals(normPhone))
                        && !cleanName.equals(normPhone) && !cleanName.equals(oldName)) {
                    existing.setName(cleanName);
                    repository.save(existing);
                    updated++;
                }
            } else {
                if (maxContacts != null && currentCount >= maxContacts) {
                    skippedLimit++;
                    continue;
                }
                Contact created = new Contact();
                created.setName(cleanName);
                created.setPhoneNumber(normPhone);
                created.setGroupName("WhatsApp");
                created.setOrganization(organization);
                repository.save(created);
                byNormPhone.put(normPhone, created);
                currentCount++;
                added++;
            }
        }

        result.put("added", added);
        result.put("updated", updated);
        result.put("skippedLimit", skippedLimit);
        return result;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> triggerManualSync(String requestedSessionId) {
        Organization organization = currentUserService.getCurrentOrganization();
        List<Device> devices = deviceRepository.findByOrganization(organization);
        Device target = null;

        if (requestedSessionId != null && !requestedSessionId.isBlank()) {
            target = devices.stream()
                    .filter(d -> requestedSessionId.equals(d.getSessionId()))
                    .findFirst()
                    .orElse(null);
        }
        if (target == null) {
            target = devices.stream()
                    .filter(d -> Boolean.TRUE.equals(d.getIsDefault()) && "connected".equalsIgnoreCase(d.getStatus()))
                    .findFirst()
                    .orElse(devices.stream()
                            .filter(d -> "connected".equalsIgnoreCase(d.getStatus()))
                            .findFirst()
                            .orElse(devices.isEmpty() ? null : devices.get(0)));
        }

        if (target == null || target.getSessionId() == null) {
            throw new IllegalStateException("Tidak ada perangkat WhatsApp yang terdaftar.");
        }

        String url = wajsUrl + "/sessions/" + target.getSessionId() + "/sync-contacts";
        Map<String, Object> response = restTemplate.postForObject(url, Map.of(), Map.class);
        return response != null ? response : Map.of("status", "error", "message", "Empty response from WAJS");
    }
}
