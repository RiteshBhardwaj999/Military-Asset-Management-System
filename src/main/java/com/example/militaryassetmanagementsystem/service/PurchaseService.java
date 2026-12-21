package com.example.militaryassetmanagementsystem.service;

import com.example.militaryassetmanagementsystem.audit.AuditService;
import com.example.militaryassetmanagementsystem.domain.Base;
import com.example.militaryassetmanagementsystem.domain.EquipmentType;
import com.example.militaryassetmanagementsystem.domain.Purchase;
import com.example.militaryassetmanagementsystem.dto.MovementDtos.PurchaseDto;
import com.example.militaryassetmanagementsystem.dto.MovementDtos.PurchaseRequest;
import com.example.militaryassetmanagementsystem.repository.PurchaseRepository;
import com.example.militaryassetmanagementsystem.security.AccessGuard;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static com.example.militaryassetmanagementsystem.audit.AuditService.details;

@Service
public class PurchaseService {

    public static final int MAX_RESULTS = 1000;

    private final PurchaseRepository purchases;
    private final ReferenceDataService ref;
    private final AccessGuard guard;
    private final AuditService audit;
    private final EntityManager em;

    public PurchaseService(PurchaseRepository purchases, ReferenceDataService ref, AccessGuard guard,
                           AuditService audit, EntityManager em) {
        this.purchases = purchases;
        this.ref = ref;
        this.guard = guard;
        this.audit = audit;
        this.em = em;
    }

    @Transactional
    public PurchaseDto create(PurchaseRequest req) {
        guard.requireBase(req.baseId());
        ReferenceDataService.requireNotFuture(req.purchaseDate(), "purchaseDate");
        Base base = ref.base(req.baseId());
        EquipmentType eq = ref.equipmentType(req.equipmentTypeId());

        Purchase p = purchases.save(new Purchase(base, eq, req.quantity(), req.unitCost(), trim(req.supplier()),
                trim(req.referenceNo()), req.purchaseDate(), trim(req.remarks()), ref.currentUserEntity()));

        audit.record("PURCHASE_CREATED", "Purchase", p.getId(), details(
                "base", base.getName(), "equipment", eq.getName(), "quantity", p.getQuantity(),
                "unitCost", p.getUnitCost(), "supplier", p.getSupplier(), "referenceNo", p.getReferenceNo(),
                "purchaseDate", p.getPurchaseDate()));
        return PurchaseDto.from(p);
    }

    @Transactional(readOnly = true)
    public List<PurchaseDto> search(LocalDate startDate, LocalDate endDate, Long baseId, Long equipmentTypeId) {
        Long scopedBase = guard.scopeBase(baseId);
        JpqlFilter f = new JpqlFilter("select p from Purchase p join fetch p.base join fetch p.equipmentType "
                + "join fetch p.createdBy");
        if (startDate != null) f.and("p.purchaseDate >= :from", "from", startDate);
        if (endDate != null) f.and("p.purchaseDate <= :to", "to", endDate);
        if (scopedBase != null) f.and("p.base.id = :baseId", "baseId", scopedBase);
        if (equipmentTypeId != null) f.and("p.equipmentType.id = :eq", "eq", equipmentTypeId);
        f.orderBy("p.purchaseDate desc, p.id desc");
        return f.list(em, Purchase.class, MAX_RESULTS).stream().map(PurchaseDto::from).toList();
    }

    static String trim(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
