package com.example.militaryassetmanagementsystem.repository;

import com.example.militaryassetmanagementsystem.domain.EquipmentType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EquipmentTypeRepository extends JpaRepository<EquipmentType, Long> {
    boolean existsByNameIgnoreCase(String name);
}
