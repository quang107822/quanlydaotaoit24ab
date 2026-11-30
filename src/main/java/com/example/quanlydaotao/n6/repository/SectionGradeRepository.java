package com.example.quanlydaotao.n6.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.quanlydaotao.n6.entity.SectionGrade;

public interface SectionGradeRepository extends JpaRepository<SectionGrade, UUID> {

    List<SectionGrade> findByCourseRegistrationIdIn(Collection<UUID> registrationIds);

    Optional<SectionGrade> findByCourseRegistrationId(UUID courseRegistrationId);
}
