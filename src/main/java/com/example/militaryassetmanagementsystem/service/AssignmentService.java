package com.example.militaryassetmanagementsystem.service;

import com.example.militaryassetmanagementsystem.audit.AuditService;
import com.example.militaryassetmanagementsystem.domain.Assignment;
import com.example.militaryassetmanagementsystem.domain.Base;
import com.example.militaryassetmanagementsystem.domain.EquipmentType;
import com.example.militaryassetmanagementsystem.domain.Expenditure;
import com.example.militaryassetmanagementsystem.dto.MovementDtos.*;
import com.example.militaryassetmanagementsystem.exception.ApiException;
import com.example.militaryassetmanagementsystem.repository.AssignmentRepository;
import com.example.militaryassetmanagementsystem.repository.ExpenditureRepository;
import com.example.militaryassetmanagementsystem.security.AccessGuard;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static com.example.militaryassetmanagementsystem.audit.AuditService.details;
import static com.example.militaryassetmanagementsystem.service.PurchaseService.trim;

/** Assignment of assets to personnel, their return, and expenditure (consumption / write-off). */
@Service
public class AssignmentService {

    private final AssignmentRepository assignments;
    private final ExpenditureRepository expenditures;
    private final ReferenceDataService ref;
    private final AccessGuard guard;
    private final AuditService audit;
    private final EntityManager em;

    public AssignmentService(AssignmentRepository assignments, ExpenditureRepository expenditures,
                             ReferenceDataService ref, AccessGuard guard, AuditService audit, EntityManager em) {
        this.assignments = assignments;
        this.expenditures = expenditures;
        this.ref = ref;
        this.guard = guard;
        this.audit = audit;
        this.em = em;
    }

    // ------------------------------------------------------------------ assignments

    @Transactional
    public AssignmentDto assign(AssignmentRequest req) {
        guard.requireBase(req.baseId());
        ReferenceDataService.requireNotFuture(req.assignedDate(), "assignedDate");
        Base base = ref.lockBase(req.baseId());
        EquipmentType eq = ref.equipmentType(req.equipmentTypeId());
        ref.requireStock(base.getId(), eq.getId(), req.quantity(), base.getName(), eq.getName());

        Assignment a = assignments.save(new Assignment(base, eq, req.quantity(), req.personnelName().trim(),
                req.personnelId().trim(), trim(req.unitName()), req.assignedDate(), trim(req.remarks()),
                ref.currentUserEntity()));

        audit.record("ASSET_ASSIGNED", "Assignment", a.getId(), details(
                "base", base.getName(), "equipment", eq.getName(), "quantity", a.getQuantity(),
                "personnelName", a.getPersonnelName(), "personnelId", a.getPersonnelId(),
                "unit", a.getUnitName(), "assignedDate", a.getAssignedDate()));
        return AssignmentDto.from(a);
    }

    @Transactional
    public AssignmentDto markReturned(Long id, ReturnRequest req) {
        Assignment a = assignments.findById(id).orElseThrow(() -> ApiException.notFound("Assignment", id));
        guard.requireBase(a.getBase().getId());
        if (a.getStatus() != Assignment.Status.ACTIVE) {
            throw ApiException.conflict("Assignment " + id + " has already been returned");
        }
        ReferenceDataService.requireNotFuture(req.returnedDate(), "returnedDate");
        if (req.returnedDate().isBefore(a.getAssignedDate())) {
            throw ApiException.badRequest("returnedDate cannot be before the assigned date");
        }
        a.markReturned(req.returnedDate());

        audit.record("ASSET_RETURNED", "Assignment", a.getId(), details(
                "base", a.getBase().getName(), "equipment", a.getEquipmentType().getName(),
                "quantity", a.getQuantity(), "personnelId", a.getPersonnelId(), "returnedDate", a.getReturnedDate()));
        return AssignmentDto.from(a);
    }

    @Transactional(readOnly = true)
    public List<AssignmentDto> searchAssignments(LocalDate startDate, LocalDate endDate, Long baseId,
                                                 Long equipmentTypeId, Assignment.Status status) {
        Long scopedBase = guard.scopeBase(baseId);
        JpqlFilter f = new JpqlFilter("select a from Assignment a join fetch a.base join fetch a.equipmentType "
                + "join fetch a.createdBy");
        if (startDate != null) f.and("a.assignedDate >= :from", "from", startDate);
        if (endDate != null) f.and("a.assignedDate <= :to", "to", endDate);
        if (scopedBase != null) f.and("a.base.id = :baseId", "baseId", scopedBase);
        if (equipmentTypeId != null) f.and("a.equipmentType.id = :eq", "eq", equipmentTypeId);
        if (status != null) f.and("a.status = :status", "status", status);
        f.orderBy("a.assignedDate desc, a.id desc");
        return f.list(em, Assignment.class, PurchaseService.MAX_RESULTS).stream().map(AssignmentDto::from).toList();
    }

    // ------------------------------------------------------------------ expenditures

    @Transactional
    public ExpenditureDto expend(ExpenditureRequest req) {
        guard.requireBase(req.baseId());
        ReferenceDataService.requireNotFuture(req.expendedDate(), "expendedDate");
        Base base = ref.lockBase(req.baseId());
        EquipmentType eq = ref.equipmentType(req.equipmentTypeId());
        ref.requireStock(base.getId(), eq.getId(), req.quantity(), base.getName(), eq.getName());

        Expenditure e = expenditures.save(new Expenditure(base, eq, req.quantity(), req.expendedDate(),
                req.reason().trim(), trim(req.remarks()), ref.currentUserEntity()));

        audit.record("ASSET_EXPENDED", "Expenditure", e.getId(), details(
                "base", base.getName(), "equipment", eq.getName(), "quantity", e.getQuantity(),
                "reason", e.getReason(), "expendedDate", e.getExpendedDate()));
        return ExpenditureDto.from(e);
    }

    @Transactional(readOnly = true)
    public List<ExpenditureDto> searchExpenditures(LocalDate startDate, LocalDate endDate, Long baseId,
                                                   Long equipmentTypeId) {
        Long scopedBase = guard.scopeBase(baseId);
        JpqlFilter f = new JpqlFilter("select e from Expenditure e join fetch e.base join fetch e.equipmentType "
                + "join fetch e.createdBy");
        if (startDate != null) f.and("e.expendedDate >= :from", "from", startDate);
        if (endDate != null) f.and("e.expendedDate <= :to", "to", endDate);
        if (scopedBase != null) f.and("e.base.id = :baseId", "baseId", scopedBase);
        if (equipmentTypeId != null) f.and("e.equipmentType.id = :eq", "eq", equipmentTypeId);
        f.orderBy("e.expendedDate desc, e.id desc");
        return f.list(em, Expenditure.class, PurchaseService.MAX_RESULTS).stream().map(ExpenditureDto::from).toList();
    }
}
