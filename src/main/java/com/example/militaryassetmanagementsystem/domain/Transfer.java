package com.example.militaryassetmanagementsystem.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "transfers")
public class Transfer {

    public enum Status { REQUESTED, APPROVED, REJECTED, CANCELLED, RECEIVED }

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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.REQUESTED;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by")
    private AppUser createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by")
    private AppUser approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "approved_date")
    private LocalDate approvedDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "received_by")
    private AppUser receivedBy;

    @Column(name = "received_at")
    private Instant receivedAt;

    @Column(name = "received_date")
    private LocalDate receivedDate;

    @Column(name = "rejection_reason", length = 300)
    private String rejectionReason;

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

    public void approve(AppUser approver, LocalDate approvedDate) {
        this.status = Status.APPROVED;
        this.approvedBy = approver;
        this.approvedAt = Instant.now();
        this.approvedDate = approvedDate;
    }

    public void reject(AppUser reviewer, String reason) {
        this.status = Status.REJECTED;
        this.approvedBy = reviewer;
        this.approvedAt = Instant.now();
        this.rejectionReason = reason;
    }

    public void markReceived(AppUser receiver, LocalDate receivedDate) {
        this.status = Status.RECEIVED;
        this.receivedBy = receiver;
        this.receivedAt = Instant.now();
        this.receivedDate = receivedDate;
    }

    public void cancel(String reason) {
        this.status = Status.CANCELLED;
        if (reason != null && !reason.isBlank()) {
            this.rejectionReason = reason;
        }
    }

    public Long getId() { return id; }
    public Base getFromBase() { return fromBase; }
    public Base getToBase() { return toBase; }
    public EquipmentType getEquipmentType() { return equipmentType; }
    public int getQuantity() { return quantity; }
    public LocalDate getTransferDate() { return transferDate; }
    public String getReferenceNo() { return referenceNo; }
    public String getRemarks() { return remarks; }
    public Status getStatus() { return status; }
    public AppUser getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public AppUser getApprovedBy() { return approvedBy; }
    public Instant getApprovedAt() { return approvedAt; }
    public LocalDate getApprovedDate() { return approvedDate; }
    public AppUser getReceivedBy() { return receivedBy; }
    public Instant getReceivedAt() { return receivedAt; }
    public LocalDate getReceivedDate() { return receivedDate; }
    public String getRejectionReason() { return rejectionReason; }
}
