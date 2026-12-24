package com.example.militaryassetmanagementsystem.dto;

import com.example.militaryassetmanagementsystem.domain.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Requests and views for purchases, transfers, assignments and expenditures. */
public final class MovementDtos {

    private MovementDtos() {
    }

    // ---------------------------------------------------------------- purchases

    public record PurchaseRequest(
            @NotNull Long baseId,
            @NotNull Long equipmentTypeId,
            @NotNull @Positive @Max(1_000_000) Integer quantity,
            @PositiveOrZero @Digits(integer = 12, fraction = 2) BigDecimal unitCost,
            @Size(max = 150) String supplier,
            @Size(max = 60) String referenceNo,
            @NotNull LocalDate purchaseDate,
            @Size(max = 500) String remarks) {
    }

    public record PurchaseDto(Long id, Long baseId, String baseName, Long equipmentTypeId, String equipmentName,
                              EquipmentCategory category, String unit, int quantity, BigDecimal unitCost,
                              BigDecimal totalCost, String supplier, String referenceNo, LocalDate purchaseDate,
                              String remarks, String createdBy, Instant createdAt) {
        public static PurchaseDto from(Purchase p) {
            BigDecimal total = p.getUnitCost() == null ? null : p.getUnitCost().multiply(BigDecimal.valueOf(p.getQuantity()));
            return new PurchaseDto(p.getId(), p.getBase().getId(), p.getBase().getName(),
                    p.getEquipmentType().getId(), p.getEquipmentType().getName(), p.getEquipmentType().getCategory(),
                    p.getEquipmentType().getUnit(), p.getQuantity(), p.getUnitCost(), total, p.getSupplier(),
                    p.getReferenceNo(), p.getPurchaseDate(), p.getRemarks(), p.getCreatedBy().getUsername(),
                    p.getCreatedAt());
        }
    }

    // ---------------------------------------------------------------- transfers

    public record TransferRequest(
            @NotNull Long fromBaseId,
            @NotNull Long toBaseId,
            @NotNull Long equipmentTypeId,
            @NotNull @Positive @Max(1_000_000) Integer quantity,
            @NotNull LocalDate transferDate,
            @Size(max = 60) String referenceNo,
            @Size(max = 500) String remarks) {
    }

    public record TransferDateRequest(LocalDate date) {
    }

    public record TransferReasonRequest(@Size(max = 300) String reason) {
    }

    public record TransferDto(Long id, Long fromBaseId, String fromBaseName, Long toBaseId, String toBaseName,
                              Long equipmentTypeId, String equipmentName, EquipmentCategory category, String unit,
                              int quantity, LocalDate transferDate, String referenceNo, String remarks,
                              Transfer.Status status,
                              String createdBy, Instant createdAt,
                              String approvedBy, Instant approvedAt, LocalDate approvedDate,
                              String receivedBy, Instant receivedAt, LocalDate receivedDate,
                              String rejectionReason) {
        public static TransferDto from(Transfer t) {
            return new TransferDto(t.getId(), t.getFromBase().getId(), t.getFromBase().getName(),
                    t.getToBase().getId(), t.getToBase().getName(), t.getEquipmentType().getId(),
                    t.getEquipmentType().getName(), t.getEquipmentType().getCategory(), t.getEquipmentType().getUnit(),
                    t.getQuantity(), t.getTransferDate(), t.getReferenceNo(), t.getRemarks(),
                    t.getStatus(),
                    t.getCreatedBy().getUsername(), t.getCreatedAt(),
                    t.getApprovedBy() == null ? null : t.getApprovedBy().getUsername(), t.getApprovedAt(), t.getApprovedDate(),
                    t.getReceivedBy() == null ? null : t.getReceivedBy().getUsername(), t.getReceivedAt(), t.getReceivedDate(),
                    t.getRejectionReason());
        }
    }

    // ---------------------------------------------------------------- assignments

    public record AssignmentRequest(
            @NotNull Long baseId,
            @NotNull Long equipmentTypeId,
            @NotNull @Positive @Max(1_000_000) Integer quantity,
            @NotBlank @Size(max = 120) String personnelName,
            @NotBlank @Size(max = 40) String personnelId,
            @Size(max = 120) String unitName,
            @NotNull LocalDate assignedDate,
            @Size(max = 500) String remarks) {
    }

    public record ReturnRequest(@NotNull LocalDate returnedDate) {
    }

    public record AssignmentDto(Long id, Long baseId, String baseName, Long equipmentTypeId, String equipmentName,
                                EquipmentCategory category, String unit, int quantity, String personnelName,
                                String personnelId, String unitName, LocalDate assignedDate,
                                Assignment.Status status, LocalDate returnedDate, String remarks, String createdBy,
                                Instant createdAt) {
        public static AssignmentDto from(Assignment a) {
            return new AssignmentDto(a.getId(), a.getBase().getId(), a.getBase().getName(),
                    a.getEquipmentType().getId(), a.getEquipmentType().getName(), a.getEquipmentType().getCategory(),
                    a.getEquipmentType().getUnit(), a.getQuantity(), a.getPersonnelName(), a.getPersonnelId(),
                    a.getUnitName(), a.getAssignedDate(), a.getStatus(), a.getReturnedDate(), a.getRemarks(),
                    a.getCreatedBy().getUsername(), a.getCreatedAt());
        }
    }

    // ---------------------------------------------------------------- expenditures

    public record ExpenditureRequest(
            @NotNull Long baseId,
            @NotNull Long equipmentTypeId,
            @NotNull @Positive @Max(1_000_000) Integer quantity,
            @NotNull LocalDate expendedDate,
            @NotBlank @Size(max = 200) String reason,
            @Size(max = 500) String remarks) {
    }

    public record ExpenditureDto(Long id, Long baseId, String baseName, Long equipmentTypeId, String equipmentName,
                                 EquipmentCategory category, String unit, int quantity, LocalDate expendedDate,
                                 String reason, String remarks, String createdBy, Instant createdAt) {
        public static ExpenditureDto from(Expenditure e) {
            return new ExpenditureDto(e.getId(), e.getBase().getId(), e.getBase().getName(),
                    e.getEquipmentType().getId(), e.getEquipmentType().getName(), e.getEquipmentType().getCategory(),
                    e.getEquipmentType().getUnit(), e.getQuantity(), e.getExpendedDate(), e.getReason(),
                    e.getRemarks(), e.getCreatedBy().getUsername(), e.getCreatedAt());
        }
    }
}
