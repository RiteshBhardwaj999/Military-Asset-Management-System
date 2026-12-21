package com.example.militaryassetmanagementsystem.repository;

import com.example.militaryassetmanagementsystem.domain.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
