package com.example.militaryassetmanagementsystem.web;

import com.example.militaryassetmanagementsystem.dto.ReferenceDtos.*;
import com.example.militaryassetmanagementsystem.service.ReferenceDataService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ReferenceDataController {

    private final ReferenceDataService service;

    public ReferenceDataController(ReferenceDataService service) {
        this.service = service;
    }

    @GetMapping("/bases")
    public List<BaseDto> bases() {
        return service.listBases();
    }

    @PostMapping("/bases")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public BaseDto createBase(@Valid @RequestBody CreateBaseRequest request) {
        return service.createBase(request);
    }

    @GetMapping("/equipment-types")
    public List<EquipmentTypeDto> equipmentTypes() {
        return service.listEquipmentTypes();
    }

    @PostMapping("/equipment-types")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public EquipmentTypeDto createEquipmentType(@Valid @RequestBody CreateEquipmentTypeRequest request) {
        return service.createEquipmentType(request);
    }

    /** Currently available stock at a base, used by forms to show what can be transferred/assigned/expended. */
    @GetMapping("/stock")
    public StockDto stock(@RequestParam(required = false) Long baseId, @RequestParam Long equipmentTypeId) {
        return service.stock(baseId, equipmentTypeId);
    }
}
