package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.entity.Product;
import com.zelvira.wagateway.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/products", "/api/products"})
@Tag(name = "Products", description = "CRUD API for Product")
public class ProductController {

    @Autowired
    private ProductService service;

    @GetMapping
    @Operation(summary = "Get all Products")
    public List<Product> getAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get Product by ID")
    public ResponseEntity<Product> getById(@PathVariable Long id) {
        return service.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @Operation(summary = "Create a new Product")
    public Product create(@RequestBody Product entity) {
        if (entity.getSku() == null || entity.getSku().trim().isEmpty()) {
            entity.setSku("PRD-" + System.currentTimeMillis());
        }
        if (entity.getQty() == null) {
            entity.setQty(0);
        }
        if (entity.getPrice() == null) {
            entity.setPrice(0.0);
        }
        return service.save(entity);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing Product")
    public ResponseEntity<Product> update(@PathVariable Long id, @RequestBody Product entityDetails) {
        return service.findById(id).map(existing -> {
            if (entityDetails.getName() != null) existing.setName(entityDetails.getName());
            if (entityDetails.getCategory() != null) existing.setCategory(entityDetails.getCategory());
            if (entityDetails.getPrice() != null) existing.setPrice(entityDetails.getPrice());
            if (entityDetails.getQty() != null) existing.setQty(entityDetails.getQty());
            if (entityDetails.getDescription() != null) existing.setDescription(entityDetails.getDescription());
            if (entityDetails.getImageUrl() != null) existing.setImageUrl(entityDetails.getImageUrl());
            if (entityDetails.getSku() != null) existing.setSku(entityDetails.getSku());
            if (entityDetails.getIsActive() != null) existing.setIsActive(entityDetails.getIsActive());
            Product updated = service.save(existing);
            return ResponseEntity.ok(updated);
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a Product")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
