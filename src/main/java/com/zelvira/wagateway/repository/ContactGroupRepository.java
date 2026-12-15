package com.zelvira.wagateway.repository;

import com.zelvira.wagateway.entity.ContactGroup;
import com.zelvira.wagateway.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ContactGroupRepository extends JpaRepository<ContactGroup, Long> {
    java.util.List<ContactGroup> findByOrganization(Organization organization);

    java.util.Optional<ContactGroup> findByIdAndOrganization(Long id, Organization organization);
}
