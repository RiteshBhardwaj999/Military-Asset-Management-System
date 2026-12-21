package com.example.militaryassetmanagementsystem.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "purchases")
public class Purchase {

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

    @Column(name = "unit_cost", precision = 14, scale = 2)
    private BigDecimal unitCost;

    @Column(length = 150)
    private String supplier;

    @Column(name = "reference_no", length = 60)
    private String referenceNo;

    @Column(name = "purchase_date", nullable = false)
    private LocalDate purchaseDate;

    @Column(length = 500)
    private String remarks;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by")
    private AppUser createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Purchase() {
    }

    public Purchase(Base base, EquipmentType equipmentType, int quantity, BigDecimal unitCost, String supplier,
                    String referenceNo, LocalDate purchaseDate, String remarks, AppUser createdBy) {
        this.base = base;
        this.equipmentType = equipmentType;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.supplier = supplier;
        this.referenceNo = referenceNo;
        this.purchaseDate = purchaseDate;
        this.remarks = remarks;
        this.createdBy = createdBy;
    }

    public Long getId() { return id; }
    public Base getBase() { return base; }
    public EquipmentType getEquipmentType() { return equipmentType; }
    public int getQuantity() { return quantity; }
    public BigDecimal getUnitCost() { return unitCost; }
    public String getSupplier() { return supplier; }
    public String getReferenceNo() { return referenceNo; }
    public LocalDate getPurchaseDate() { return purchaseDate; }
    public String getRemarks() { return remarks; }
    public AppUser getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
