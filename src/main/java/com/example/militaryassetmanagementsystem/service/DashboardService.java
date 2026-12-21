package com.example.militaryassetmanagementsystem.service;

import com.example.militaryassetmanagementsystem.domain.EquipmentType;
import com.example.militaryassetmanagementsystem.dto.DashboardDtos.*;
import com.example.militaryassetmanagementsystem.dto.MovementDtos.PurchaseDto;
import com.example.militaryassetmanagementsystem.dto.MovementDtos.TransferDto;
import com.example.militaryassetmanagementsystem.exception.ApiException;
import com.example.militaryassetmanagementsystem.repository.EquipmentTypeRepository;
import com.example.militaryassetmanagementsystem.security.AccessGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final InventoryService inventory;
    private final EquipmentTypeRepository equipmentTypes;
    private final PurchaseService purchases;
    private final TransferService transfers;
    private final AccessGuard guard;

    public DashboardService(InventoryService inventory, EquipmentTypeRepository equipmentTypes,
                            PurchaseService purchases, TransferService transfers, AccessGuard guard) {
        this.inventory = inventory;
        this.equipmentTypes = equipmentTypes;
        this.purchases = purchases;
        this.transfers = transfers;
        this.guard = guard;
    }

    public DashboardSummary summary(LocalDate startDate, LocalDate endDate, Long baseId, Long equipmentTypeId) {
        Period p = period(startDate, endDate);
        Long scopedBase = guard.scopeBase(baseId);

        Map<Long, Figures> byEquipment = inventory.figuresByEquipment(scopedBase, equipmentTypeId, p.start, p.end);
        Map<Long, EquipmentType> types = equipmentTypes.findAllById(byEquipment.keySet()).stream()
                .collect(Collectors.toMap(EquipmentType::getId, Function.identity()));

        List<EquipmentBalance> breakdown = byEquipment.entrySet().stream()
                .map(e -> {
                    EquipmentType t = types.get(e.getKey());
                    return new EquipmentBalance(t.getId(), t.getName(), t.getCategory(), t.getUnit(), e.getValue());
                })
                .sorted(Comparator.comparing((EquipmentBalance b) -> b.category().name())
                        .thenComparing(EquipmentBalance::equipmentName))
                .toList();

        Figures totals = breakdown.stream().map(EquipmentBalance::figures)
                .reduce(InventoryService.ZERO, InventoryService::add);
        return new DashboardSummary(p.start, p.end, scopedBase, equipmentTypeId, totals, breakdown);
    }

    /** Drill-down behind the "Net Movement" figure: the individual purchases and transfers in the period. */
    public NetMovementDetail netMovement(LocalDate startDate, LocalDate endDate, Long baseId, Long equipmentTypeId) {
        Period p = period(startDate, endDate);
        Long scopedBase = guard.scopeBase(baseId);

        List<PurchaseDto> purchaseList = purchases.search(p.start, p.end, scopedBase, equipmentTypeId);
        List<TransferDto> in = transfers.search(p.start, p.end, scopedBase, equipmentTypeId, TransferService.Direction.IN);
        List<TransferDto> out = transfers.search(p.start, p.end, scopedBase, equipmentTypeId, TransferService.Direction.OUT);

        long pTotal = purchaseList.stream().mapToLong(PurchaseDto::quantity).sum();
        long inTotal = in.stream().mapToLong(TransferDto::quantity).sum();
        long outTotal = out.stream().mapToLong(TransferDto::quantity).sum();
        return new NetMovementDetail(p.start, p.end, pTotal, inTotal, outTotal, pTotal + inTotal - outTotal,
                purchaseList, in, out);
    }

    private record Period(LocalDate start, LocalDate end) {
    }

    /** Defaults to month-to-date when no dates are supplied. */
    private static Period period(LocalDate start, LocalDate end) {
        LocalDate e = end != null ? end : LocalDate.now();
        LocalDate s = start != null ? start : e.withDayOfMonth(1);
        if (s.isAfter(e)) throw ApiException.badRequest("startDate must be on or before endDate");
        return new Period(s, e);
    }
}
