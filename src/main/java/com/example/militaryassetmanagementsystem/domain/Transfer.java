package com.example.militaryassetmanagementsystem.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "transfers")
public class Transfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_base_id")
    private Base fromBase;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "to_base_id")
    private Base toBase;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipment_type_id")
    private EquipmentType equipmentType;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "transfer_date", nullable = false)
    private LocalDate transferDate;

    @Column(name = "reference_no", length = 60)
    private String referenceNo;

    @Column(length = 500)
    private String remarks;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by")
    private AppUser createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Transfer() {
    }

    public Transfer(Base fromBase, Base toBase, EquipmentType equipmentType, int quantity, LocalDate transferDate,
                    String referenceNo, String remarks, AppUser createdBy) {
        this.fromBase = fromBase;
        this.toBase = toBase;
        this.equipmentType = equipmentType;
        this.quantity = quantity;
        this.transferDate = transferDate;
        this.referenceNo = referenceNo;
        this.remarks = remarks;
        this.createdBy = createdBy;
    }

    public Long getId() { return id; }
    public Base getFromBase() { return fromBase; }
    public Base getToBase() { return toBase; }
    public EquipmentType getEquipmentType() { return equipmentType; }
    public int getQuantity() { return quantity; }
    public LocalDate getTransferDate() { return transferDate; }
    public String getReferenceNo() { return referenceNo; }
    public String getRemarks() { return remarks; }
    public AppUser getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
