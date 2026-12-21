package com.example.militaryassetmanagementsystem.repository;

import com.example.militaryassetmanagementsystem.domain.Transfer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransferRepository extends JpaRepository<Transfer, Long> {
}
