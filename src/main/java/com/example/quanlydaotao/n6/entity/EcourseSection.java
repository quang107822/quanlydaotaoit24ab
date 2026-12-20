package com.example.quanlydaotao.n6.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.Data;
import org.hibernate.annotations.Nationalized;

@Entity
@Table(name = "ecourse_sections", uniqueConstraints = @UniqueConstraint(
        name = "UQ_ecourse_sections_semester_code",
        columnNames = {"semester_id", "code"}))
@Data
public class EcourseSection {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "course_id", nullable = false)
    private UUID courseId;

    @Column(name = "semester_id", nullable = false)
    private UUID semesterId;

    @Column(name = "lecturer_id")
    private UUID lecturerId;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(name = "course_code", nullable = false, length = 100)
    private String courseCode;

    @Column(name = "course_name", nullable = false, length = 255)
    @Nationalized
    private String courseName;

    @Column(nullable = false)
    private Integer credits;

    @Column(name = "max_capacity", nullable = false)
    private Integer maxCapacity;

    @Column(name = "current_enrolled", nullable = false)
    private Integer currentEnrolled = 0;

    @Column(nullable = false)
    private Integer status = 1;

    @Column(name = "attendance_weight")
    private Integer attendanceWeight = 10;

    @Column(name = "regular_weight")
    private Integer regularWeight = 20;

    @Column(name = "midterm_weight")
    private Integer midtermWeight = 20;

    @Column(name = "exam_weight")
    private Integer examWeight = 50;

    @Version
    @Column(name = "row_version", nullable = false)
    private Long rowVersion = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (currentEnrolled == null) {
            currentEnrolled = 0;
        }
        if (status == null) {
            status = 1;
        }
        if (attendanceWeight == null) {
            attendanceWeight = 10;
        }
        if (regularWeight == null) {
            regularWeight = 20;
        }
        if (midtermWeight == null) {
            midtermWeight = 20;
        }
        if (examWeight == null) {
            examWeight = 50;
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
