package com.example.militaryassetmanagementsystem.web;

import com.example.militaryassetmanagementsystem.domain.Transfer;
import com.example.militaryassetmanagementsystem.dto.MovementDtos.TransferDateRequest;
import com.example.militaryassetmanagementsystem.dto.MovementDtos.TransferDto;
import com.example.militaryassetmanagementsystem.dto.MovementDtos.TransferReasonRequest;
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
            @RequestParam(defaultValue = "ALL") TransferService.Direction direction,
            @RequestParam(required = false) Transfer.Status status) {
        return service.search(startDate, endDate, baseId, equipmentTypeId, direction, status);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransferDto create(@Valid @RequestBody TransferRequest request) {
        return service.create(request);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN','BASE_COMMANDER')")
    public TransferDto approve(@PathVariable Long id,
                               @RequestBody(required = false) @Valid TransferDateRequest request) {
        return service.approve(id, request == null ? null : request.date());
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN','BASE_COMMANDER')")
    public TransferDto reject(@PathVariable Long id,
                              @RequestBody(required = false) @Valid TransferReasonRequest request) {
        return service.reject(id, request == null ? null : request.reason());
    }

    @PostMapping("/{id}/receive")
    public TransferDto receive(@PathVariable Long id,
                               @RequestBody(required = false) @Valid TransferDateRequest request) {
        return service.receive(id, request == null ? null : request.date());
    }

    @PostMapping("/{id}/cancel")
    public TransferDto cancel(@PathVariable Long id,
                              @RequestBody(required = false) @Valid TransferReasonRequest request) {
        return service.cancel(id, request == null ? null : request.reason());
    }
}
