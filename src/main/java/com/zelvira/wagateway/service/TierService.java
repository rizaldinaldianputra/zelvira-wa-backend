package com.zelvira.wagateway.service;

import com.zelvira.wagateway.entity.Tier;
import com.zelvira.wagateway.repository.TierRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@Service
public class TierService {

    @Autowired
    private TierRepository tierRepository;

    public List<Tier> findAll() {
        return tierRepository.findAll();
    }

    public Optional<Tier> findById(Long id) {
        return tierRepository.findById(id);
    }

    public Tier save(Tier tier) {
        return tierRepository.save(tier);
    }

    public void deleteById(Long id) {
        tierRepository.deleteById(id);
    }

    public Optional<Tier> findByName(String name) {
        return tierRepository.findByName(name);
    }
}
