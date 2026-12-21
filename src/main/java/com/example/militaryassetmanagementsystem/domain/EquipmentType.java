package com.example.militaryassetmanagementsystem.domain;

import jakarta.persistence.*;

import java.time.Instant;

/** A kind of asset tracked by quantity, e.g. "5.56mm Rifle" or "Light Utility Vehicle". */
@Entity
@Table(name = "equipment_types")
public class EquipmentType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private EquipmentCategory category;

    @Column(nullable = false, length = 30)
    private String unit = "unit";

    @Column(length = 500)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected EquipmentType() {
    }

    public EquipmentType(String name, EquipmentCategory category, String unit, String description) {
        this.name = name;
        this.category = category;
        this.unit = unit == null || unit.isBlank() ? "unit" : unit;
        this.description = description;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public EquipmentCategory getCategory() { return category; }
    public String getUnit() { return unit; }
    public String getDescription() { return description; }
    public Instant getCreatedAt() { return createdAt; }
}
