package com.zelvira.wagateway.repository;

import com.zelvira.wagateway.entity.MessageLog;
import com.zelvira.wagateway.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.time.LocalDateTime;

@Repository
public interface MessageLogRepository extends JpaRepository<MessageLog, Long> {

       List<MessageLog> findByStatusOrderBySentAtDesc(String status);

       List<MessageLog> findByStatusAndOrganizationOrderBySentAtDesc(String status, Organization organization);

       List<MessageLog> findByTargetNumberOrderBySentAtDesc(String targetNumber);

       List<MessageLog> findByDirectionOrderBySentAtDesc(String direction);

       List<MessageLog> findAllByOrderBySentAtDesc();

       List<MessageLog> findByOrganizationOrderBySentAtDesc(Organization organization);

       java.util.Optional<MessageLog> findByIdAndOrganization(Long id, Organization organization);

       long countByOrganizationAndDirectionAndStatusAndSentAtBetween(
                     Organization organization,
                     String direction,
                     String status,
                     LocalDateTime start,
                     LocalDateTime end);

       @Query("SELECT m FROM MessageLog m WHERE " +
                     "(:status IS NULL OR m.status = :status) AND " +
                     "(:direction IS NULL OR m.direction = :direction) " +
                     "ORDER BY m.sentAt DESC")
       List<MessageLog> findByFilters(String status, String direction);

       @Query("SELECT m FROM MessageLog m WHERE " +
                     "m.organization = :organization AND " +
                     "(:status IS NULL OR m.status = :status) AND " +
                     "(:direction IS NULL OR m.direction = :direction) " +
                     "ORDER BY m.sentAt DESC")
       List<MessageLog> findByFiltersAndOrganization(String status, String direction, Organization organization);
}
