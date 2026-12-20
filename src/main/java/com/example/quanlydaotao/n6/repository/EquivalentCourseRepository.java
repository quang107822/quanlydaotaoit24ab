package com.example.quanlydaotao.n6.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.quanlydaotao.n6.entity.EquivalentCourse;

public interface EquivalentCourseRepository extends JpaRepository<EquivalentCourse, UUID> {

    List<EquivalentCourse> findByIsActiveTrueAndDeletedAtIsNullOrderByCreatedAtDesc();

    Optional<EquivalentCourse> findByIdAndDeletedAtIsNull(UUID id);

    boolean existsByOriginalCourseIdAndEquivalentCourseIdAndIsActiveTrueAndDeletedAtIsNull(
            UUID originalCourseId,
            UUID equivalentCourseId);

    boolean existsByOriginalCourseIdAndEquivalentCourseIdAndIsActiveTrueAndDeletedAtIsNullAndIdNot(
            UUID originalCourseId,
            UUID equivalentCourseId,
            UUID id);

    @Query("""
            select count(relation) > 0 from EquivalentCourse relation
            where relation.isActive = true and relation.deletedAt is null
              and ((relation.originalCourseId = :courseId
                    and relation.equivalentCourseId = :relatedCourseId)
                or ((:requestedType = 1 or relation.equivalenceType = 1)
                    and relation.originalCourseId = :relatedCourseId
                    and relation.equivalentCourseId = :courseId))
            """)
    boolean existsActiveRelationship(
            @Param("courseId") UUID courseId,
            @Param("relatedCourseId") UUID relatedCourseId,
            @Param("requestedType") Integer requestedType);

    @Query("""
            select count(relation) > 0 from EquivalentCourse relation
            where relation.isActive = true and relation.deletedAt is null
              and relation.id <> :excludedId
              and ((relation.originalCourseId = :courseId
                    and relation.equivalentCourseId = :relatedCourseId)
                or ((:requestedType = 1 or relation.equivalenceType = 1)
                    and relation.originalCourseId = :relatedCourseId
                    and relation.equivalentCourseId = :courseId))
            """)
    boolean existsActiveRelationshipExcluding(
            @Param("courseId") UUID courseId,
            @Param("relatedCourseId") UUID relatedCourseId,
            @Param("excludedId") UUID excludedId,
            @Param("requestedType") Integer requestedType);
}
