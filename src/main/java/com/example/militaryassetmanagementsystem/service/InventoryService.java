package com.example.militaryassetmanagementsystem.service;

import com.example.militaryassetmanagementsystem.domain.Assignment;
import com.example.militaryassetmanagementsystem.domain.Transfer;
import com.example.militaryassetmanagementsystem.dto.DashboardDtos.Figures;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Derives balances from the movement ledger (purchases, transfers, assignments, expenditures).
 * Nothing is stored as a running total, so every figure can be traced back to dated source records.
 *
 * <pre>
 *   stock effect: +purchase  +transfer in  -transfer out  -assigned  +returned  -expended
 * </pre>
 */
@Service
@Transactional(readOnly = true)
public class InventoryService {

    private final EntityManager em;

    public InventoryService(EntityManager em) {
        this.em = em;
    }

    /** A movement source: entity, its date column, its base column and an optional extra condition. */
    private enum Metric {
        PURCHASES("Purchase", "purchaseDate", "base"),
        TRANSFER_IN("Transfer", "receivedDate", "toBase"),
        TRANSFER_OUT("Transfer", "approvedDate", "fromBase"),
        ASSIGNED("Assignment", "assignedDate", "base"),
        RETURNED("Assignment", "returnedDate", "base"),
        EXPENDED("Expenditure", "expendedDate", "base");

        final String entity;
        final String dateField;
        final String baseField;

        Metric(String entity, String dateField, String baseField) {
            this.entity = entity;
            this.dateField = dateField;
            this.baseField = baseField;
        }
    }

    /**
     * Figures per equipment type for the period [start, end], filtered by base (null = all bases) and
     * equipment type (null = all types). Only equipment types with any stock or movement are returned.
     */
    public Map<Long, Figures> figuresByEquipment(Long baseId, Long equipmentTypeId, LocalDate start, LocalDate end) {
        LocalDate dayBefore = start.minusDays(1);
        Map<Metric, Map<Long, Long>> before = new HashMap<>();
        Map<Metric, Map<Long, Long>> during = new HashMap<>();
        Set<Long> equipmentIds = new HashSet<>();
        for (Metric m : Metric.values()) {
            Map<Long, Long> b = sum(m, baseId, equipmentTypeId, null, dayBefore);
            Map<Long, Long> d = sum(m, baseId, equipmentTypeId, start, end);
            before.put(m, b);
            during.put(m, d);
            equipmentIds.addAll(b.keySet());
            equipmentIds.addAll(d.keySet());
        }

        Map<Long, Figures> result = new HashMap<>();
        for (Long eq : equipmentIds) {
            long opening = balance(before, eq);
            long purchases = get(during, Metric.PURCHASES, eq);
            long tIn = get(during, Metric.TRANSFER_IN, eq);
            long tOut = get(during, Metric.TRANSFER_OUT, eq);
            long assigned = get(during, Metric.ASSIGNED, eq);
            long returned = get(during, Metric.RETURNED, eq);
            long expended = get(during, Metric.EXPENDED, eq);
            long net = purchases + tIn - tOut;
            long closing = opening + net - assigned + returned - expended;
            result.put(eq, new Figures(opening, purchases, tIn, tOut, net, assigned, returned, expended, closing));
        }
        return result;
    }

    /** Stock currently available (unassigned, unexpended) at a base for one equipment type. */
    public long availableStock(Long baseId, Long equipmentTypeId) {
        Map<Metric, Map<Long, Long>> all = new HashMap<>();
        for (Metric m : Metric.values()) {
            all.put(m, sum(m, baseId, equipmentTypeId, null, null));
        }
        return balance(all, equipmentTypeId);
    }

    public static Figures add(Figures a, Figures b) {
        return new Figures(a.openingBalance() + b.openingBalance(), a.purchases() + b.purchases(),
                a.transferIn() + b.transferIn(), a.transferOut() + b.transferOut(),
                a.netMovement() + b.netMovement(), a.assigned() + b.assigned(), a.returned() + b.returned(),
                a.expended() + b.expended(), a.closingBalance() + b.closingBalance());
    }

    public static final Figures ZERO = new Figures(0, 0, 0, 0, 0, 0, 0, 0, 0);

    // ------------------------------------------------------------------ internals

    private static long balance(Map<Metric, Map<Long, Long>> sums, Long eq) {
        return get(sums, Metric.PURCHASES, eq) + get(sums, Metric.TRANSFER_IN, eq) - get(sums, Metric.TRANSFER_OUT, eq)
                - get(sums, Metric.ASSIGNED, eq) + get(sums, Metric.RETURNED, eq) - get(sums, Metric.EXPENDED, eq);
    }

    private static long get(Map<Metric, Map<Long, Long>> sums, Metric m, Long eq) {
        return sums.getOrDefault(m, Map.of()).getOrDefault(eq, 0L);
    }

    private Map<Long, Long> sum(Metric m, Long baseId, Long equipmentTypeId, LocalDate from, LocalDate to) {
        JpqlFilter f = new JpqlFilter("select x.equipmentType.id, sum(x.quantity) from " + m.entity + " x");
        if (from != null) f.and("x." + m.dateField + " >= :from", "from", from);
        if (to != null) f.and("x." + m.dateField + " <= :to", "to", to);
        if (baseId != null) f.and("x." + m.baseField + ".id = :baseId", "baseId", baseId);
        if (equipmentTypeId != null) f.and("x.equipmentType.id = :eq", "eq", equipmentTypeId);
        if (m == Metric.RETURNED) f.and("x.status = :status", "status", Assignment.Status.RETURNED);
        if (m == Metric.TRANSFER_IN) f.and("x.status = :tStatus", "tStatus", Transfer.Status.RECEIVED);
        if (m == Metric.TRANSFER_OUT) {
            f.and("x.status in (:tStatuses)", "tStatuses", List.of(Transfer.Status.APPROVED, Transfer.Status.RECEIVED));
        }
        f.groupBy("x.equipmentType.id");

        Map<Long, Long> out = new HashMap<>();
        List<Object[]> rows = f.list(em, Object[].class, 0);
        for (Object[] row : rows) {
            out.put(((Number) row[0]).longValue(), row[1] == null ? 0L : ((Number) row[1]).longValue());
        }
        return out;
    }
}
