package com.example.militaryassetmanagementsystem.web;

import com.example.militaryassetmanagementsystem.dto.MovementDtos.TransferDto;
import com.example.militaryassetmanagementsystem.dto.MovementDtos.TransferRequest;
import com.example.militaryassetmanagementsystem.service.TransferService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/transfers")
@PreAuthorize("hasAnyRole('ADMIN','BASE_COMMANDER','LOGISTICS_OFFICER')")
public class TransferController {

    private final TransferService service;

    public TransferController(TransferService service) {
        this.service = service;
    }

    @GetMapping
    public List<TransferDto> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long baseId,
            @RequestParam(required = false) Long equipmentTypeId,
            @RequestParam(defaultValue = "ALL") TransferService.Direction direction) {
        return service.search(startDate, endDate, baseId, equipmentTypeId, direction);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransferDto create(@Valid @RequestBody TransferRequest request) {
        return service.create(request);
    }
}
