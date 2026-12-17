package com.zelvira.wagateway.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.util.List;

@Data
@Entity
@Table(name = "tiers")
public class Tier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    private Long price = 0L;
    private String description;

    private Integer maxConnects;
    private Integer maxSends;
    private Integer maxImports;
    private Integer maxDevices;
    private Integer maxContacts;
    private Integer maxMessagesPerMonth;
    private Integer maxActiveCampaigns;
    private Integer maxAutoResponderRules;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "tier_menus", joinColumns = @JoinColumn(name = "tier_id"))
    @Column(name = "menu")
    private List<String> accessibleMenus;
}
