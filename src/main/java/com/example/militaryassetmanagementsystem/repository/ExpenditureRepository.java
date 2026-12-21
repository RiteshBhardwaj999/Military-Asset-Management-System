package com.example.militaryassetmanagementsystem.repository;

import com.example.militaryassetmanagementsystem.domain.Expenditure;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExpenditureRepository extends JpaRepository<Expenditure, Long> {
}
