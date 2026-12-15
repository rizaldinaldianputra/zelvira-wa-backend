package com.zelvira.wagateway.service;

import com.zelvira.wagateway.entity.Contact;
import com.zelvira.wagateway.entity.ContactGroup;
import com.zelvira.wagateway.entity.Organization;
import com.zelvira.wagateway.repository.ContactGroupRepository;
import com.zelvira.wagateway.repository.ContactRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class ContactGroupService {

    @Autowired
    private ContactGroupRepository repository;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private CurrentUserService currentUserService;

    public List<ContactGroup> findAll() {
        return repository.findByOrganization(currentUserService.getCurrentOrganization());
    }

    public Optional<ContactGroup> findById(Long id) {
        return repository.findByIdAndOrganization(id, currentUserService.getCurrentOrganization());
    }

    public ContactGroup save(ContactGroup entity) {
        entity.setOrganization(currentUserService.getCurrentOrganization());
        return repository.save(entity);
    }

    public void deleteById(Long id) {
        findById(id).ifPresent(repository::delete);
    }

    public Map<String, Object> updateGroupMembers(Long groupId, List<Long> contactIds) {
        Organization org = currentUserService.getCurrentOrganization();
        ContactGroup group = repository.findByIdAndOrganization(groupId, org)
                .orElseThrow(() -> new RuntimeException("Group not found"));

        Set<Long> selectedSet = contactIds != null ? new HashSet<>(contactIds) : Set.of();
        List<Contact> allContacts = contactRepository.findByOrganization(org);

        int memberCount = 0;
        int updatedCount = 0;
        for (Contact contact : allContacts) {
            boolean shouldBeInGroup = selectedSet.contains(contact.getId());
            boolean currentlyInGroup = group.getName().equals(contact.getGroupName());

            if (shouldBeInGroup) {
                memberCount++;
                if (!currentlyInGroup) {
                    contact.setGroupName(group.getName());
                    contactRepository.save(contact);
                    updatedCount++;
                }
            } else if (currentlyInGroup) {
                contact.setGroupName(null);
                contactRepository.save(contact);
                updatedCount++;
            }
        }

        return Map.of(
                "groupId", group.getId(),
                "groupName", group.getName(),
                "memberCount", memberCount,
                "updatedCount", updatedCount
        );
    }
}
