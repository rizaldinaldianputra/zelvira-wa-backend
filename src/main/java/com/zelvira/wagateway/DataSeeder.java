package com.zelvira.wagateway;

import com.zelvira.wagateway.entity.Role;
import com.zelvira.wagateway.entity.Organization;
import com.zelvira.wagateway.entity.Tier;
import com.zelvira.wagateway.entity.User;
import com.zelvira.wagateway.repository.OrganizationRepository;
import com.zelvira.wagateway.repository.TierRepository;
import com.zelvira.wagateway.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

@Component
public class DataSeeder implements CommandLineRunner {

    @Autowired
    private TierRepository tierRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) throws Exception {
        // Initialize 3 Default Tiers: Free, Starter, Pro
        Tier freeTier = seedTier("Free", 0L, "Paket dasar gratis untuk mencoba Zelvira WA Gateway",
                1, 100, 500, 1, 3, 100,
                Arrays.asList("dashboard", "contacts", "devices", "products"));

        seedTier("Starter", 99000L, "Cocok untuk UMKM & toko online berkembang",
                3, 2500, 10000, 5, 10, 500,
                Arrays.asList("dashboard", "contacts", "groups", "devices", "campaigns", "schedule", "autoresponder",
                        "products", "logs"));

        seedTier("Pro", 249000L, "Kapasitas besar untuk bisnis & agensi",
                10, 25000, 100000, 50, 50, 5000,
                Arrays.asList("dashboard", "contacts", "groups", "devices", "campaigns", "schedule", "autoresponder",
                        "ai-assistant", "products", "logs", "settings"));

        // Initialize Super Admin
        if (!userRepository.existsByUsername("superadmin")) {
            User superAdmin = new User();
            superAdmin.setUsername("superadmin");
            superAdmin.setEmail("superadmin@zelvira.com");
            superAdmin.setPassword(passwordEncoder.encode("superadmin123"));
            superAdmin.setRole(Role.ROLE_SUPER_ADMIN);
            superAdmin.setTier(freeTier);
            Organization organization = new Organization();
            organization.setName("Zelvira Admin");
            superAdmin.setOrganization(organizationRepository.save(organization));
            userRepository.save(superAdmin);
        }

        userRepository.findByOrganizationIsNull().forEach(user -> {
            Organization organization = new Organization();
            organization.setName(user.getUsername() + "'s Organization");
            user.setOrganization(organizationRepository.save(organization));
            userRepository.save(user);
        });
    }

    private Tier seedTier(String name, long price, String description, int maxDevices, int maxContacts, int maxMessages,
            int maxCampaigns, int maxAutoResponder, int maxImports, List<String> menus) {
        Tier tier = tierRepository.findByName(name).orElse(null);
        if (tier == null) {
            tier = new Tier();
            tier.setName(name);
            tier.setPrice(price);
            tier.setDescription(description);
            tier.setMaxDevices(maxDevices);
            tier.setMaxConnects(maxDevices);
            tier.setMaxContacts(maxContacts);
            tier.setMaxMessagesPerMonth(maxMessages);
            tier.setMaxSends(maxMessages);
            tier.setMaxActiveCampaigns(maxCampaigns);
            tier.setMaxAutoResponderRules(maxAutoResponder);
            tier.setMaxImports(maxImports);
            tier.setAccessibleMenus(menus);
            return tierRepository.save(tier);
        } else {
            boolean modified = false;
            if (tier.getPrice() == null || (price > 0 && tier.getPrice() == 0L)) {
                tier.setPrice(price);
                modified = true;
            }
            if (tier.getDescription() == null || tier.getDescription().isBlank()) {
                tier.setDescription(description);
                modified = true;
            }
            if (tier.getMaxDevices() == null) {
                tier.setMaxDevices(maxDevices);
                modified = true;
            }
            if (tier.getMaxConnects() == null) {
                tier.setMaxConnects(maxDevices);
                modified = true;
            }
            if (tier.getMaxContacts() == null) {
                tier.setMaxContacts(maxContacts);
                modified = true;
            }
            if (tier.getMaxMessagesPerMonth() == null) {
                tier.setMaxMessagesPerMonth(maxMessages);
                modified = true;
            }
            if (tier.getMaxSends() == null) {
                tier.setMaxSends(maxMessages);
                modified = true;
            }
            if (tier.getMaxActiveCampaigns() == null) {
                tier.setMaxActiveCampaigns(maxCampaigns);
                modified = true;
            }
            if (tier.getMaxAutoResponderRules() == null) {
                tier.setMaxAutoResponderRules(maxAutoResponder);
                modified = true;
            }
            if (tier.getMaxImports() == null) {
                tier.setMaxImports(maxImports);
                modified = true;
            }
            if (tier.getAccessibleMenus() == null || tier.getAccessibleMenus().isEmpty()) {
                tier.setAccessibleMenus(menus);
                modified = true;
            }
            if (modified) {
                return tierRepository.save(tier);
            }
            return tier;
        }
    }
}
