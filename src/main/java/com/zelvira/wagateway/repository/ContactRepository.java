package com.zelvira.wagateway.repository;

import com.zelvira.wagateway.entity.Contact;
import com.zelvira.wagateway.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ContactRepository extends JpaRepository<Contact, Long> {
    java.util.List<Contact> findByGroupName(String groupName);

    java.util.List<Contact> findByGroupNameAndOrganization(String groupName, Organization organization);

    java.util.List<Contact> findByOrganization(Organization organization);

    java.util.Optional<Contact> findByIdAndOrganization(Long id, Organization organization);

    long countByOrganization(Organization organization);
}
