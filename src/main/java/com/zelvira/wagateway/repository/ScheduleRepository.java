package com.zelvira.wagateway.repository;

import com.zelvira.wagateway.entity.Schedule;
import com.zelvira.wagateway.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ScheduleRepository extends JpaRepository<Schedule, Long> {
    java.util.List<Schedule> findByOrganization(Organization organization);

    java.util.Optional<Schedule> findByIdAndOrganization(Long id, Organization organization);
}
