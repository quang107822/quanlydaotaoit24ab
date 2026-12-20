package com.example.quanlydaotao.n6.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.quanlydaotao.n6.entity.CourseLookup;

public interface CourseLookupRepository extends JpaRepository<CourseLookup, UUID> {

    boolean existsByCodeIgnoreCase(String code);

    @Query("""
            select c from CourseLookup c
            where c.deletedAt is null and (c.isActive is null or c.isActive = true)
            order by c.code
            """)
    List<CourseLookup> findActiveCourses();

    @Query("""
            select c from CourseLookup c
            where c.id = :id and c.deletedAt is null and (c.isActive is null or c.isActive = true)
            """)
    Optional<CourseLookup> findActiveById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select c from CourseLookup c
            where c.id = :id and c.deletedAt is null and (c.isActive is null or c.isActive = true)
            """)
    Optional<CourseLookup> findActiveByIdForUpdate(@Param("id") UUID id);
}
