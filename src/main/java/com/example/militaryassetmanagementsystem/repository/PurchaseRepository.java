package com.example.militaryassetmanagementsystem.repository;

import com.example.militaryassetmanagementsystem.domain.Purchase;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchaseRepository extends JpaRepository<Purchase, Long> {
}
