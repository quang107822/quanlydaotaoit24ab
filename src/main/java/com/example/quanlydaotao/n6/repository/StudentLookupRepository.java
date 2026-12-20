package com.example.quanlydaotao.n6.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.quanlydaotao.n6.entity.StudentLookup;

public interface StudentLookupRepository extends JpaRepository<StudentLookup, UUID> {

    Optional<StudentLookup> findFirstByCodeIgnoreCase(String code);

    Optional<StudentLookup> findFirstById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from StudentLookup s where s.id = :id")
    Optional<StudentLookup> findByIdForUpdate(@Param("id") UUID id);

    List<StudentLookup> findAllByOrderByCodeAsc();
}
