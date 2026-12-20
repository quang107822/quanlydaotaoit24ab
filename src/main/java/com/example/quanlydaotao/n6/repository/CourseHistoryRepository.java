package com.example.quanlydaotao.n6.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CourseHistoryRepository {

    private static final String COMPLETED_ATTEMPTS_QUERY = """
            WITH attempt_scores AS (
                SELECT r.id AS registration_id,
                       SUM(CASE WHEN scg.score IS NULL THEN 0
                                ELSE scg.score * gc.weight_percentage / 100.0 END) AS final_score,
                       SUM(CASE WHEN scg.id IS NULL THEN 1 ELSE 0 END) AS missing_scores,
                       COUNT(scg.id) AS graded_components
                FROM course_registrations r
                JOIN courses_classes cc ON cc.id = r.course_class_id
                JOIN grade_components gc
                  ON gc.course_class_id = cc.id
                  AND LOWER(CAST(gc.is_active AS VARCHAR(5))) IN ('1', 'true', 't')
                 AND gc.deleted_at IS NULL
                LEFT JOIN student_component_grades scg
                  ON scg.registration_id = r.id
                 AND scg.component_id = gc.id
                  AND LOWER(CAST(scg.is_active AS VARCHAR(5))) IN ('1', 'true', 't')
                 AND scg.deleted_at IS NULL
                WHERE r.student_id = ?
                  AND cc.course_id = ?
                  AND r.course_class_id IS NOT NULL
                  AND r.status = 1
                  AND r.deleted_at IS NULL
                GROUP BY r.id
            )
            SELECT CASE
                       WHEN LOWER(CAST(gs.is_pass AS VARCHAR(5))) IN ('1', 'true', 't') THEN 1
                       ELSE 0
                   END
            FROM attempt_scores a
            JOIN grade_scales gs
              ON a.final_score BETWEEN gs.min_score AND gs.max_score
             AND LOWER(CAST(gs.is_active AS VARCHAR(5))) IN ('1', 'true', 't')
             AND gs.deleted_at IS NULL
            WHERE a.missing_scores = 0
              AND a.graded_components > 0
            """;

    private final JdbcTemplate jdbcTemplate;

    public CourseHistoryRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<UUID> findActivePrerequisites(UUID courseId) {
        return jdbcTemplate.query(
                """
                SELECT prerequisite_course_id
                FROM course_prerequisites
                WHERE course_id = ?
                  AND LOWER(CAST(is_active AS VARCHAR(5))) IN ('1', 'true', 't')
                  AND deleted_at IS NULL
                """,
                (resultSet, rowNumber) -> resultSet.getObject("prerequisite_course_id", UUID.class),
                courseId);
    }

    public List<Boolean> findCompletedAttemptResults(UUID studentId, UUID courseId) {
        return jdbcTemplate.query(
                COMPLETED_ATTEMPTS_QUERY,
                (resultSet, rowNumber) -> resultSet.getInt(1) == 1,
                studentId,
                courseId);
    }

    public Optional<CourseClass> findCourseClass(UUID courseClassId) {
        List<CourseClass> matches = jdbcTemplate.query(
                """
                SELECT cc.course_id, c.credits, cc.semester_id
                FROM courses_classes cc
                JOIN courses c ON c.id = cc.course_id
                WHERE cc.id = ?
                """,
                (resultSet, rowNumber) -> new CourseClass(
                        UUID.fromString(resultSet.getString("course_id")),
                        resultSet.getBigDecimal("credits"),
                        UUID.fromString(resultSet.getString("semester_id"))),
                courseClassId);
        return matches.stream().findFirst();
    }

    public record CourseClass(UUID courseId, BigDecimal credits, UUID semesterId) {
    }
}
