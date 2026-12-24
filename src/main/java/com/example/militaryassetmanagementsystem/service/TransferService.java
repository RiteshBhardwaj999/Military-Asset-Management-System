package com.example.militaryassetmanagementsystem.service;

import com.example.militaryassetmanagementsystem.audit.AuditService;
import com.example.militaryassetmanagementsystem.domain.AppUser;
import com.example.militaryassetmanagementsystem.domain.Base;
import com.example.militaryassetmanagementsystem.domain.EquipmentType;
import com.example.militaryassetmanagementsystem.domain.Role;
import com.example.militaryassetmanagementsystem.domain.Transfer;
import com.example.militaryassetmanagementsystem.dto.MovementDtos.TransferDto;
import com.example.militaryassetmanagementsystem.dto.MovementDtos.TransferRequest;
import com.example.militaryassetmanagementsystem.exception.ApiException;
import com.example.militaryassetmanagementsystem.repository.TransferRepository;
import com.example.militaryassetmanagementsystem.security.AccessGuard;
import com.example.militaryassetmanagementsystem.security.CurrentUser;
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

    /** Creates a transfer request (status REQUESTED). Stock is deducted upon approval. */
    @Transactional
    public TransferDto create(TransferRequest req) {
        if (req.fromBaseId().equals(req.toBaseId())) {
            throw ApiException.badRequest("Source and destination base must be different");
        }
        guard.requireBase(req.fromBaseId());
        ReferenceDataService.requireNotFuture(req.transferDate(), "transferDate");

        Base from = ref.base(req.fromBaseId());
        Base to = ref.base(req.toBaseId());
        EquipmentType eq = ref.equipmentType(req.equipmentTypeId());
        ref.requireStock(from.getId(), eq.getId(), req.quantity(), from.getName(), eq.getName());

        Transfer t = transfers.save(new Transfer(from, to, eq, req.quantity(), req.transferDate(),
                trim(req.referenceNo()), trim(req.remarks()), ref.currentUserEntity()));

        audit.record("TRANSFER_REQUESTED", "Transfer", t.getId(), details(
                "fromBase", from.getName(), "toBase", to.getName(), "equipment", eq.getName(),
                "quantity", t.getQuantity(), "transferDate", t.getTransferDate(), "referenceNo", t.getReferenceNo()));
        return TransferDto.from(t);
    }

    /** Approves a requested transfer and deducts stock from the source base (now in transit). */
    @Transactional
    public TransferDto approve(Long id, LocalDate date) {
        Transfer t = requireTransfer(id);
        requireCommanderOf(t.getFromBase().getId(), "approve");
        if (t.getStatus() != Transfer.Status.REQUESTED) {
            throw ApiException.conflict("Only REQUESTED transfers can be approved (current: " + t.getStatus() + ")");
        }
        LocalDate approvedDate = date != null ? date : LocalDate.now();
        ReferenceDataService.requireNotFuture(approvedDate, "approvedDate");
        if (approvedDate.isBefore(t.getTransferDate())) {
            throw ApiException.badRequest("approvedDate cannot be before the transfer request date");
        }

        Base from = ref.lockBase(t.getFromBase().getId());
        EquipmentType eq = t.getEquipmentType();
        ref.requireStock(from.getId(), eq.getId(), t.getQuantity(), from.getName(), eq.getName());

        AppUser approver = ref.currentUserEntity();
        t.approve(approver, approvedDate);

        audit.record("TRANSFER_APPROVED", "Transfer", t.getId(), details(
                "fromBase", from.getName(), "toBase", t.getToBase().getName(), "equipment", eq.getName(),
                "quantity", t.getQuantity(), "approvedDate", approvedDate));
        return TransferDto.from(t);
    }

    /** Rejects a requested transfer with an optional reason. */
    @Transactional
    public TransferDto reject(Long id, String reason) {
        Transfer t = requireTransfer(id);
        requireCommanderOf(t.getFromBase().getId(), "reject");
        if (t.getStatus() != Transfer.Status.REQUESTED) {
            throw ApiException.conflict("Only REQUESTED transfers can be rejected (current: " + t.getStatus() + ")");
        }
        AppUser reviewer = ref.currentUserEntity();
        t.reject(reviewer, trim(reason));

        audit.record("TRANSFER_REJECTED", "Transfer", t.getId(), details(
                "fromBase", t.getFromBase().getName(), "toBase", t.getToBase().getName(),
                "equipment", t.getEquipmentType().getName(), "quantity", t.getQuantity(), "reason", trim(reason)));
        return TransferDto.from(t);
    }

    /** Confirms receipt at the destination base and credits stock to it. */
    @Transactional
    public TransferDto receive(Long id, LocalDate date) {
        Transfer t = requireTransfer(id);
        guard.requireBase(t.getToBase().getId());
        if (t.getStatus() != Transfer.Status.APPROVED) {
            throw ApiException.conflict("Only APPROVED transfers can be marked received (current: " + t.getStatus() + ")");
        }
        LocalDate receivedDate = date != null ? date : LocalDate.now();
        ReferenceDataService.requireNotFuture(receivedDate, "receivedDate");
        if (t.getApprovedDate() != null && receivedDate.isBefore(t.getApprovedDate())) {
            throw ApiException.badRequest("receivedDate cannot be before the approval date");
        }

        AppUser receiver = ref.currentUserEntity();
        t.markReceived(receiver, receivedDate);

        audit.record("TRANSFER_RECEIVED", "Transfer", t.getId(), details(
                "fromBase", t.getFromBase().getName(), "toBase", t.getToBase().getName(),
                "equipment", t.getEquipmentType().getName(), "quantity", t.getQuantity(), "receivedDate", receivedDate));
        return TransferDto.from(t);
    }

    /** Cancels a requested or approved (in-transit) transfer. Cancelling an approved transfer restores stock. */
    @Transactional
    public TransferDto cancel(Long id, String reason) {
        Transfer t = requireTransfer(id);
        CurrentUser user = CurrentUser.require();
        boolean isCreator = t.getCreatedBy().getId().equals(user.id());
        boolean isSourceCommander = user.role() == Role.BASE_COMMANDER
                && t.getFromBase().getId().equals(user.baseId());

        if (t.getStatus() == Transfer.Status.REQUESTED) {
            if (!user.isAdmin() && !isCreator && !isSourceCommander) {
                throw ApiException.forbidden("You cannot cancel this transfer request");
            }
        } else if (t.getStatus() == Transfer.Status.APPROVED) {
            if (!user.isAdmin() && !isSourceCommander) {
                throw ApiException.forbidden("Only an Admin or the source Base Commander can cancel an approved transfer");
            }
        } else {
            throw ApiException.conflict("Transfer in status " + t.getStatus() + " cannot be cancelled");
        }

        t.cancel(trim(reason));
        audit.record("TRANSFER_CANCELLED", "Transfer", t.getId(), details(
                "fromBase", t.getFromBase().getName(), "toBase", t.getToBase().getName(),
                "equipment", t.getEquipmentType().getName(), "quantity", t.getQuantity(), "reason", trim(reason)));
        return TransferDto.from(t);
    }

    @Transactional(readOnly = true)
    public List<TransferDto> search(LocalDate startDate, LocalDate endDate, Long baseId, Long equipmentTypeId,
                                    Direction direction) {
        return search(startDate, endDate, baseId, equipmentTypeId, direction, null);
    }

    @Transactional(readOnly = true)
    public List<TransferDto> search(LocalDate startDate, LocalDate endDate, Long baseId, Long equipmentTypeId,
                                    Direction direction, Transfer.Status status) {
        Long scopedBase = guard.scopeBase(baseId);
        JpqlFilter f = new JpqlFilter("select t from Transfer t join fetch t.fromBase join fetch t.toBase "
                + "join fetch t.equipmentType join fetch t.createdBy "
                + "left join fetch t.approvedBy left join fetch t.receivedBy");
        if (startDate != null) f.and("t.transferDate >= :from", "from", startDate);
        if (endDate != null) f.and("t.transferDate <= :to", "to", endDate);
        if (equipmentTypeId != null) f.and("t.equipmentType.id = :eq", "eq", equipmentTypeId);
        if (status != null) f.and("t.status = :status", "status", status);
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

    private Transfer requireTransfer(Long id) {
        return transfers.findById(id).orElseThrow(() -> ApiException.notFound("Transfer", id));
    }

    private static void requireCommanderOf(Long baseId, String action) {
        CurrentUser user = CurrentUser.require();
        if (user.isAdmin()) return;
        if (user.role() != Role.BASE_COMMANDER || !baseId.equals(user.baseId())) {
            throw ApiException.forbidden("Only an Admin or the source Base Commander can " + action + " this transfer");
        }
    }
}
