package com.example.militaryassetmanagementsystem.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;

/** Assets consumed, destroyed or written off (e.g. ammunition fired in training). */
@Entity
@Table(name = "expenditures")
public class Expenditure {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "base_id")
    private Base base;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipment_type_id")
    private EquipmentType equipmentType;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "expended_date", nullable = false)
    private LocalDate expendedDate;

    @Column(nullable = false, length = 200)
    private String reason;

    @Column(length = 500)
    private String remarks;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by")
    private AppUser createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Expenditure() {
    }

    public Expenditure(Base base, EquipmentType equipmentType, int quantity, LocalDate expendedDate, String reason,
                       String remarks, AppUser createdBy) {
        this.base = base;
        this.equipmentType = equipmentType;
        this.quantity = quantity;
        this.expendedDate = expendedDate;
        this.reason = reason;
        this.remarks = remarks;
        this.createdBy = createdBy;
    }

    public Long getId() { return id; }
    public Base getBase() { return base; }
    public EquipmentType getEquipmentType() { return equipmentType; }
    public int getQuantity() { return quantity; }
    public LocalDate getExpendedDate() { return expendedDate; }
    public String getReason() { return reason; }
    public String getRemarks() { return remarks; }
    public AppUser getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
