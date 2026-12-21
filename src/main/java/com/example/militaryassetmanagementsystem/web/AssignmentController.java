package com.example.militaryassetmanagementsystem.web;

import com.example.militaryassetmanagementsystem.domain.Assignment;
import com.example.militaryassetmanagementsystem.dto.MovementDtos.*;
import com.example.militaryassetmanagementsystem.service.AssignmentService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasAnyRole('ADMIN','BASE_COMMANDER')")
public class AssignmentController {

    private final AssignmentService service;

    public AssignmentController(AssignmentService service) {
        this.service = service;
    }

    @GetMapping("/assignments")
    public List<AssignmentDto> assignments(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long baseId,
            @RequestParam(required = false) Long equipmentTypeId,
            @RequestParam(required = false) Assignment.Status status) {
        return service.searchAssignments(startDate, endDate, baseId, equipmentTypeId, status);
    }

    @PostMapping("/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentDto assign(@Valid @RequestBody AssignmentRequest request) {
        return service.assign(request);
    }

    @PostMapping("/assignments/{id}/return")
    public AssignmentDto markReturned(@PathVariable Long id, @Valid @RequestBody ReturnRequest request) {
        return service.markReturned(id, request);
    }

    @GetMapping("/expenditures")
    public List<ExpenditureDto> expenditures(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long baseId,
            @RequestParam(required = false) Long equipmentTypeId) {
        return service.searchExpenditures(startDate, endDate, baseId, equipmentTypeId);
    }

    @PostMapping("/expenditures")
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenditureDto expend(@Valid @RequestBody ExpenditureRequest request) {
        return service.expend(request);
    }
}
