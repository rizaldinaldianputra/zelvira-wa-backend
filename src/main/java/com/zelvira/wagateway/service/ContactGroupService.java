package com.zelvira.wagateway.service;

import com.zelvira.wagateway.entity.ContactGroup;
import com.zelvira.wagateway.repository.ContactGroupRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ContactGroupService {

    @Autowired
    private ContactGroupRepository repository;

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
}
