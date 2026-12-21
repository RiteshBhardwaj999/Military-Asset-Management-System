package com.example.militaryassetmanagementsystem.repository;

import com.example.militaryassetmanagementsystem.domain.Assignment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {
}
