package com.zelvira.wagateway.service;

import com.zelvira.wagateway.entity.Schedule;
import com.zelvira.wagateway.repository.ScheduleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ScheduleService {

    @Autowired
    private ScheduleRepository repository;

    @Autowired
    private CurrentUserService currentUserService;

    public List<Schedule> findAll() {
        return repository.findByOrganization(currentUserService.getCurrentOrganization());
    }

    public Optional<Schedule> findById(Long id) {
        return repository.findByIdAndOrganization(id, currentUserService.getCurrentOrganization());
    }

    public Schedule save(Schedule entity) {
        entity.setOrganization(currentUserService.getCurrentOrganization());
        return repository.save(entity);
    }

    public void deleteById(Long id) {
        findById(id).ifPresent(repository::delete);
    }
}
