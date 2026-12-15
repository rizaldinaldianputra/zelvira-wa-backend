package com.zelvira.wagateway.service;

import com.zelvira.wagateway.entity.AppSetting;
import com.zelvira.wagateway.repository.AppSettingRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class AppSettingService {

    @Autowired
    private AppSettingRepository repository;

    @Autowired
    private CurrentUserService currentUserService;

    public List<AppSetting> findAll() {
        return repository.findByOrganization(currentUserService.getCurrentOrganization());
    }

    public Optional<AppSetting> findById(Long id) {
        return repository.findByIdAndOrganization(id, currentUserService.getCurrentOrganization());
    }

    public AppSetting save(AppSetting entity) {
        entity.setOrganization(currentUserService.getCurrentOrganization());
        return repository.save(entity);
    }

    public void deleteById(Long id) {
        findById(id).ifPresent(repository::delete);
    }
}
