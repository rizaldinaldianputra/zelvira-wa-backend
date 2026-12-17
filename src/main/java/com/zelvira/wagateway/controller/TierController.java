package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.entity.Tier;
import com.zelvira.wagateway.service.TierService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tiers")
public class TierController {

    @Autowired
    private TierService tierService;

    @GetMapping
    public List<Tier> getAllTiers() {
        return tierService.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Tier> getTierById(@PathVariable Long id) {
        return tierService.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public Tier createTier(@RequestBody Tier tier) {
        return tierService.save(tier);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Tier> updateTier(@PathVariable Long id, @RequestBody Tier tierDetails) {
        return tierService.findById(id).map(tier -> {
            tier.setName(tierDetails.getName());
            tier.setPrice(tierDetails.getPrice() != null ? tierDetails.getPrice() : 0L);
            tier.setDescription(tierDetails.getDescription());
            tier.setMaxConnects(tierDetails.getMaxConnects());
            tier.setMaxSends(tierDetails.getMaxSends());
            tier.setMaxImports(tierDetails.getMaxImports());
            tier.setMaxDevices(tierDetails.getMaxDevices());
            tier.setMaxContacts(tierDetails.getMaxContacts());
            tier.setMaxMessagesPerMonth(tierDetails.getMaxMessagesPerMonth());
            tier.setMaxActiveCampaigns(tierDetails.getMaxActiveCampaigns());
            tier.setMaxAutoResponderRules(tierDetails.getMaxAutoResponderRules());
            tier.setAccessibleMenus(tierDetails.getAccessibleMenus());
            Tier updatedTier = tierService.save(tier);
            return ResponseEntity.ok(updatedTier);
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTier(@PathVariable Long id) {
        if (tierService.findById(id).isPresent()) {
            tierService.deleteById(id);
            return ResponseEntity.ok().build();
        }
        return ResponseEntity.notFound().build();
    }
}
