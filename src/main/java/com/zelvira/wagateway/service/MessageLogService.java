package com.zelvira.wagateway.service;

import com.zelvira.wagateway.entity.MessageLog;
import com.zelvira.wagateway.entity.Organization;
import com.zelvira.wagateway.repository.MessageLogRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class MessageLogService {

    @Autowired
    private MessageLogRepository repository;

    @Autowired
    private CurrentUserService currentUserService;

    @Autowired
    private TierLimitService tierLimitService;

    public List<MessageLog> findAll() {
        return repository.findByOrganizationOrderBySentAtDesc(currentUserService.getCurrentOrganization());
    }

    public Optional<MessageLog> findById(Long id) {
        return repository.findByIdAndOrganization(id, currentUserService.getCurrentOrganization());
    }

    public List<MessageLog> findByStatus(String status) {
        return repository.findByStatusAndOrganizationOrderBySentAtDesc(status,
                currentUserService.getCurrentOrganization());
    }

    public List<MessageLog> findByFilters(String status, String direction) {
        Organization organization = currentUserService.getCurrentOrganization();
        if ((status == null || status.isBlank()) && (direction == null || direction.isBlank())) {
            return repository.findByOrganizationOrderBySentAtDesc(organization);
        }
        return repository.findByFiltersAndOrganization(
                (status != null && !status.isBlank()) ? status : null,
                (direction != null && !direction.isBlank()) ? direction : null,
                organization);
    }

    public MessageLog save(MessageLog entity) {
        if (entity.getOrganization() == null) {
            entity.setOrganization(currentUserService.getCurrentOrganization());
        }
        if ("OUT".equalsIgnoreCase(entity.getDirection()) && "SENT".equalsIgnoreCase(entity.getStatus())) {
            tierLimitService.enforceMonthlyMessageLimit(entity.getOrganization());
        }
        return repository.save(entity);
    }

    /**
     * Create a log entry from the WAJS webhook.
     */
    public MessageLog createFromWebhook(String direction, String targetNumber, String senderNumber,
            String messageContent, String status,
            String sourceLabel, String errorReason) {
        return createFromWebhook(direction, targetNumber, senderNumber, messageContent, status, sourceLabel,
                errorReason, null);
    }

    public MessageLog createFromWebhook(String direction, String targetNumber, String senderNumber,
            String messageContent, String status,
            String sourceLabel, String errorReason,
            Organization organization) {
        MessageLog log = new MessageLog();
        log.setDirection(direction);
        log.setTargetNumber(targetNumber);
        log.setSenderNumber(senderNumber);
        log.setMessageContent(messageContent);
        log.setStatus(status);
        log.setSourceLabel(sourceLabel != null ? sourceLabel : "Manual Chat");
        log.setErrorReason(errorReason);
        log.setSentAt(LocalDateTime.now());
        log.setOrganization(organization);
        return repository.save(log);
    }

    public void deleteById(Long id) {
        findById(id).ifPresent(repository::delete);
    }
}
