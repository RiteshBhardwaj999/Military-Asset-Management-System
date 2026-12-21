package com.example.militaryassetmanagementsystem.service;

import com.example.militaryassetmanagementsystem.audit.AuditService;
import com.example.militaryassetmanagementsystem.domain.Base;
import com.example.militaryassetmanagementsystem.domain.EquipmentType;
import com.example.militaryassetmanagementsystem.domain.Transfer;
import com.example.militaryassetmanagementsystem.dto.MovementDtos.TransferDto;
import com.example.militaryassetmanagementsystem.dto.MovementDtos.TransferRequest;
import com.example.militaryassetmanagementsystem.exception.ApiException;
import com.example.militaryassetmanagementsystem.repository.TransferRepository;
import com.example.militaryassetmanagementsystem.security.AccessGuard;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static com.example.militaryassetmanagementsystem.audit.AuditService.details;
import static com.example.militaryassetmanagementsystem.service.PurchaseService.trim;

@Service
public class TransferService {

    /** Direction relative to the base filter. */
    public enum Direction { ALL, IN, OUT }

    private final TransferRepository transfers;
    private final ReferenceDataService ref;
    private final AccessGuard guard;
    private final AuditService audit;
    private final EntityManager em;

    public TransferService(TransferRepository transfers, ReferenceDataService ref, AccessGuard guard,
                           AuditService audit, EntityManager em) {
        this.transfers = transfers;
        this.ref = ref;
        this.guard = guard;
        this.audit = audit;
        this.em = em;
    }

    /** Moves stock from one base to another. Non-admins may only send stock out of their own base. */
    @Transactional
    public TransferDto create(TransferRequest req) {
        if (req.fromBaseId().equals(req.toBaseId())) {
            throw ApiException.badRequest("Source and destination base must be different");
        }
        guard.requireBase(req.fromBaseId());
        ReferenceDataService.requireNotFuture(req.transferDate(), "transferDate");

        Base from = ref.lockBase(req.fromBaseId());
        Base to = ref.base(req.toBaseId());
        EquipmentType eq = ref.equipmentType(req.equipmentTypeId());
        ref.requireStock(from.getId(), eq.getId(), req.quantity(), from.getName(), eq.getName());

        Transfer t = transfers.save(new Transfer(from, to, eq, req.quantity(), req.transferDate(),
                trim(req.referenceNo()), trim(req.remarks()), ref.currentUserEntity()));

        audit.record("TRANSFER_CREATED", "Transfer", t.getId(), details(
                "fromBase", from.getName(), "toBase", to.getName(), "equipment", eq.getName(),
                "quantity", t.getQuantity(), "transferDate", t.getTransferDate(), "referenceNo", t.getReferenceNo()));
        return TransferDto.from(t);
    }

    @Transactional(readOnly = true)
    public List<TransferDto> search(LocalDate startDate, LocalDate endDate, Long baseId, Long equipmentTypeId,
                                    Direction direction) {
        Long scopedBase = guard.scopeBase(baseId);
        JpqlFilter f = new JpqlFilter("select t from Transfer t join fetch t.fromBase join fetch t.toBase "
                + "join fetch t.equipmentType join fetch t.createdBy");
        if (startDate != null) f.and("t.transferDate >= :from", "from", startDate);
        if (endDate != null) f.and("t.transferDate <= :to", "to", endDate);
        if (equipmentTypeId != null) f.and("t.equipmentType.id = :eq", "eq", equipmentTypeId);
        if (scopedBase != null) {
            switch (direction == null ? Direction.ALL : direction) {
                case IN -> f.and("t.toBase.id = :baseId", "baseId", scopedBase);
                case OUT -> f.and("t.fromBase.id = :baseId", "baseId", scopedBase);
                case ALL -> f.and("(t.fromBase.id = :baseId or t.toBase.id = :baseId)", "baseId", scopedBase);
            }
        }
        f.orderBy("t.transferDate desc, t.createdAt desc, t.id desc");
        return f.list(em, Transfer.class, PurchaseService.MAX_RESULTS).stream().map(TransferDto::from).toList();
    }
}
