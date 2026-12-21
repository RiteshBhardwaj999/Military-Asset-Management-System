package com.example.militaryassetmanagementsystem.dto;

import com.example.militaryassetmanagementsystem.domain.Base;
import com.example.militaryassetmanagementsystem.domain.EquipmentCategory;
import com.example.militaryassetmanagementsystem.domain.EquipmentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Bases and equipment types. */
public final class ReferenceDtos {

    private ReferenceDtos() {
    }

    public record BaseDto(Long id, String code, String name, String location) {
        public static BaseDto from(Base b) {
            return new BaseDto(b.getId(), b.getCode(), b.getName(), b.getLocation());
        }
    }

    public record CreateBaseRequest(@NotBlank @Size(max = 20) String code,
                                    @NotBlank @Size(max = 120) String name,
                                    @Size(max = 200) String location) {
    }

    public record EquipmentTypeDto(Long id, String name, EquipmentCategory category, String unit, String description) {
        public static EquipmentTypeDto from(EquipmentType e) {
            return new EquipmentTypeDto(e.getId(), e.getName(), e.getCategory(), e.getUnit(), e.getDescription());
        }
    }

    public record CreateEquipmentTypeRequest(@NotBlank @Size(max = 120) String name,
                                             @NotNull EquipmentCategory category,
                                             @Size(max = 30) String unit,
                                             @Size(max = 500) String description) {
    }

    public record StockDto(Long baseId, Long equipmentTypeId, long available) {
    }
}
