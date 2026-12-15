package com.zelvira.wagateway.service;

import com.zelvira.wagateway.entity.Organization;
import com.zelvira.wagateway.entity.Product;
import com.zelvira.wagateway.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ProductService {

    @Autowired
    private ProductRepository repository;

    @Autowired
    private CurrentUserService currentUserService;

    public List<Product> findAll() {
        Organization org = null;
        try {
            org = currentUserService.getCurrentOrganization();
        } catch (Exception ignored) {}

        if (org == null) {
            return repository.findAll();
        }
        return repository.findByOrganization(org);
    }

    public Optional<Product> findById(Long id) {
        Organization org = null;
        try {
            org = currentUserService.getCurrentOrganization();
        } catch (Exception ignored) {}

        if (org == null) {
            return repository.findById(id);
        }
        return repository.findByIdAndOrganization(id, org);
    }

    public Product save(Product entity) {
        if (entity.getOrganization() == null) {
            try {
                Organization org = currentUserService.getCurrentOrganization();
                if (org != null) {
                    entity.setOrganization(org);
                }
            } catch (Exception ignored) {}
        }
        return repository.save(entity);
    }

    public void deleteById(Long id) {
        findById(id).ifPresent(repository::delete);
    }
}
