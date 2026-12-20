package com.example.quanlydaotao.n6.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import com.example.quanlydaotao.n6.entity.SectionSchedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SectionScheduleRepository extends JpaRepository<SectionSchedule, UUID> {

    @Query(value = """
            SELECT CAST(s.course_section_id AS VARCHAR(36)) AS "courseSectionId",
                   s.day_of_week AS "dayOfWeek",
                   s.start_period AS "startPeriod",
                   s.end_period AS "endPeriod",
                   MIN(s.start_date) AS "firstDate",
                   MAX(s.end_date) AS "lastDate",
                   e.code AS "lecturerCode",
                   e.full_name AS "lecturerName",
                   r.room_code AS "roomCode",
                   r.room_name AS "roomName",
                   COUNT(*) AS "sessionCount"
            FROM schedules s
            LEFT JOIN employees e ON e.id = s.employee_id
            LEFT JOIN rooms r ON r.id = s.room_id
            WHERE s.course_section_id IN (:sectionIds)
              AND s.deleted_at IS NULL
            GROUP BY s.course_section_id, s.day_of_week, s.start_period, s.end_period,
                     s.employee_id, s.room_id, e.code, e.full_name, r.room_code, r.room_name
            ORDER BY s.course_section_id, s.day_of_week, s.start_period
            """, nativeQuery = true)
    List<SectionScheduleSummary> findSummariesByCourseSectionIdIn(
            @Param("sectionIds") Collection<UUID> sectionIds);

    List<SectionSchedule> findByCourseSectionIdAndDeletedAtIsNullOrderByDayOfWeekAscStartPeriodAsc(
            UUID courseSectionId);

    @Query("""
            select count(s) > 0 from SectionSchedule s
            where s.courseSectionId = :courseSectionId
              and s.deletedAt is null
              and s.dayOfWeek = :dayOfWeek
              and s.startPeriod <= :endPeriod
              and s.endPeriod >= :startPeriod
            """)
    boolean existsOverlappingPeriod(
            @Param("courseSectionId") UUID courseSectionId,
            @Param("dayOfWeek") Integer dayOfWeek,
            @Param("startPeriod") Integer startPeriod,
            @Param("endPeriod") Integer endPeriod);
}
