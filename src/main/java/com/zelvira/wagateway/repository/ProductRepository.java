package com.zelvira.wagateway.repository;

import com.zelvira.wagateway.entity.Product;
import com.zelvira.wagateway.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    java.util.List<Product> findByOrganization(Organization organization);

    java.util.Optional<Product> findByIdAndOrganization(Long id, Organization organization);
}
