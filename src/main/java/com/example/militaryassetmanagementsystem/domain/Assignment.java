package com.example.militaryassetmanagementsystem.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;

/** Assets issued to a member of personnel. Stock leaves the base pool on assignment and comes back on return. */
@Entity
@Table(name = "assignments")
public class Assignment {

    public enum Status { ACTIVE, RETURNED }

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

    @Column(name = "personnel_name", nullable = false, length = 120)
    private String personnelName;

    @Column(name = "personnel_id", nullable = false, length = 40)
    private String personnelId;

    @Column(name = "unit_name", length = 120)
    private String unitName;

    @Column(name = "assigned_date", nullable = false)
    private LocalDate assignedDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.ACTIVE;

    @Column(name = "returned_date")
    private LocalDate returnedDate;

    @Column(length = 500)
    private String remarks;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by")
    private AppUser createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Assignment() {
    }

    public Assignment(Base base, EquipmentType equipmentType, int quantity, String personnelName, String personnelId,
                      String unitName, LocalDate assignedDate, String remarks, AppUser createdBy) {
        this.base = base;
        this.equipmentType = equipmentType;
        this.quantity = quantity;
        this.personnelName = personnelName;
        this.personnelId = personnelId;
        this.unitName = unitName;
        this.assignedDate = assignedDate;
        this.remarks = remarks;
        this.createdBy = createdBy;
    }

    public void markReturned(LocalDate date) {
        this.status = Status.RETURNED;
        this.returnedDate = date;
    }

    public Long getId() { return id; }
    public Base getBase() { return base; }
    public EquipmentType getEquipmentType() { return equipmentType; }
    public int getQuantity() { return quantity; }
    public String getPersonnelName() { return personnelName; }
    public String getPersonnelId() { return personnelId; }
    public String getUnitName() { return unitName; }
    public LocalDate getAssignedDate() { return assignedDate; }
    public Status getStatus() { return status; }
    public LocalDate getReturnedDate() { return returnedDate; }
    public String getRemarks() { return remarks; }
    public AppUser getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
