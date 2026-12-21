package com.example.militaryassetmanagementsystem.repository;

import com.example.militaryassetmanagementsystem.domain.Base;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface BaseRepository extends JpaRepository<Base, Long> {

    /**
     * Locks the base row for the rest of the transaction. Every stock-consuming operation takes this lock
     * first, so two concurrent transfers/assignments cannot both spend the same stock.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Base b where b.id = :id")
    Optional<Base> findByIdForUpdate(@Param("id") Long id);

    boolean existsByCodeIgnoreCase(String code);
    boolean existsByNameIgnoreCase(String name);
}
