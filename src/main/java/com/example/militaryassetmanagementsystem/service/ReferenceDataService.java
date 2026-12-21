package com.example.militaryassetmanagementsystem.service;

import com.example.militaryassetmanagementsystem.audit.AuditService;
import com.example.militaryassetmanagementsystem.domain.AppUser;
import com.example.militaryassetmanagementsystem.domain.Base;
import com.example.militaryassetmanagementsystem.domain.EquipmentType;
import com.example.militaryassetmanagementsystem.dto.ReferenceDtos.*;
import com.example.militaryassetmanagementsystem.exception.ApiException;
import com.example.militaryassetmanagementsystem.repository.AppUserRepository;
import com.example.militaryassetmanagementsystem.repository.BaseRepository;
import com.example.militaryassetmanagementsystem.repository.EquipmentTypeRepository;
import com.example.militaryassetmanagementsystem.security.AccessGuard;
import com.example.militaryassetmanagementsystem.security.CurrentUser;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Bases, equipment types and shared lookups used by the movement services. */
@Service
@Transactional(readOnly = true)
public class ReferenceDataService {

    private final BaseRepository bases;
    private final EquipmentTypeRepository equipment;
    private final AppUserRepository users;
    private final InventoryService inventory;
    private final AccessGuard guard;
    private final AuditService audit;

    public ReferenceDataService(BaseRepository bases, EquipmentTypeRepository equipment, AppUserRepository users,
                                InventoryService inventory, AccessGuard guard, AuditService audit) {
        this.bases = bases;
        this.equipment = equipment;
        this.users = users;
        this.inventory = inventory;
        this.guard = guard;
        this.audit = audit;
    }

    // --------------------------------------------------------------- queries

    public List<BaseDto> listBases() {
        return bases.findAll(Sort.by("name")).stream().map(BaseDto::from).toList();
    }

    public List<EquipmentTypeDto> listEquipmentTypes() {
        return equipment.findAll(Sort.by("category", "name")).stream().map(EquipmentTypeDto::from).toList();
    }

    public StockDto stock(Long baseId, Long equipmentTypeId) {
        Long scoped = guard.scopeBase(baseId);
        if (scoped == null) throw ApiException.badRequest("baseId is required");
        equipmentType(equipmentTypeId);
        return new StockDto(scoped, equipmentTypeId, inventory.availableStock(scoped, equipmentTypeId));
    }

    // --------------------------------------------------------------- admin commands

    @Transactional
    public BaseDto createBase(CreateBaseRequest req) {
        if (bases.existsByCodeIgnoreCase(req.code()) || bases.existsByNameIgnoreCase(req.name())) {
            throw ApiException.conflict("A base with this code or name already exists");
        }
        Base base = bases.save(new Base(req.code().trim().toUpperCase(), req.name().trim(), req.location()));
        audit.record("BASE_CREATED", "Base", base.getId(), Map.of("code", base.getCode(), "name", base.getName()));
        return BaseDto.from(base);
    }

    @Transactional
    public EquipmentTypeDto createEquipmentType(CreateEquipmentTypeRequest req) {
        if (equipment.existsByNameIgnoreCase(req.name())) {
            throw ApiException.conflict("An equipment type with this name already exists");
        }
        EquipmentType e = equipment.save(new EquipmentType(req.name().trim(), req.category(), req.unit(), req.description()));
        audit.record("EQUIPMENT_TYPE_CREATED", "EquipmentType", e.getId(),
                Map.of("name", e.getName(), "category", e.getCategory()));
        return EquipmentTypeDto.from(e);
    }

    // --------------------------------------------------------------- helpers for other services

    public Base base(Long id) {
        return bases.findById(id).orElseThrow(() -> ApiException.notFound("Base", id));
    }

    /** Loads and locks a base row; used before any operation that consumes stock at that base. */
    public Base lockBase(Long id) {
        return bases.findByIdForUpdate(id).orElseThrow(() -> ApiException.notFound("Base", id));
    }

    public EquipmentType equipmentType(Long id) {
        return equipment.findById(id).orElseThrow(() -> ApiException.notFound("Equipment type", id));
    }

    public AppUser currentUserEntity() {
        return users.getReferenceById(CurrentUser.require().id());
    }

    /** Rejects future dates (one day of tolerance absorbs client/server time-zone differences). */
    public static void requireNotFuture(LocalDate date, String field) {
        if (date.isAfter(LocalDate.now().plusDays(1))) {
            throw ApiException.badRequest(field + " cannot be in the future");
        }
    }

    public void requireStock(Long baseId, Long equipmentTypeId, int quantity, String baseName, String equipmentName) {
        long available = inventory.availableStock(baseId, equipmentTypeId);
        if (available < quantity) {
            throw ApiException.conflict("Insufficient stock: " + baseName + " has " + available + " x "
                    + equipmentName + " available, " + quantity + " requested");
        }
    }
}
