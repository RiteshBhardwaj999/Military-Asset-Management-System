package com.example.militaryassetmanagementsystem.dto;

import com.example.militaryassetmanagementsystem.domain.EquipmentCategory;

import java.time.LocalDate;
import java.util.List;

/**
 * Dashboard figures. For a period [startDate, endDate]:
 * <pre>
 *   netMovement    = purchases + transferIn - transferOut
 *   closingBalance = openingBalance + netMovement - assigned + returned - expended
 * </pre>
 * Opening balance is the closing balance of the day before startDate, derived from the full movement history.
 */
public final class DashboardDtos {

    private DashboardDtos() {
    }

    public record Figures(long openingBalance, long purchases, long transferIn, long transferOut, long netMovement,
                          long assigned, long returned, long expended, long closingBalance) {
    }

    public record EquipmentBalance(Long equipmentTypeId, String equipmentName, EquipmentCategory category,
                                   String unit, Figures figures) {
    }

    public record DashboardSummary(LocalDate startDate, LocalDate endDate, Long baseId, Long equipmentTypeId,
                                   Figures totals, List<EquipmentBalance> breakdown) {
    }

    public record NetMovementDetail(LocalDate startDate, LocalDate endDate, long purchasesTotal,
                                    long transferInTotal, long transferOutTotal, long netMovement,
                                    List<MovementDtos.PurchaseDto> purchases,
                                    List<MovementDtos.TransferDto> transfersIn,
                                    List<MovementDtos.TransferDto> transfersOut) {
    }
}
