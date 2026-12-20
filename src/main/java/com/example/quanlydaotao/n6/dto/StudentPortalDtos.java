package com.example.quanlydaotao.n6.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.ScheduleItem;

public final class StudentPortalDtos {

    private StudentPortalDtos() {
    }

    /** Một lớp sinh viên đã ghi danh (chỉ dữ liệu của chính sinh viên đó). */
    public record EnrollmentItem(
            UUID registrationId,
            UUID sectionId,
            String sectionCode,
            String courseCode,
            String courseName,
            Integer credits,
            UUID semesterId,
            String semesterName,
            String lecturerCode,
            String lecturerName,
            List<ScheduleItem> schedules,
            LocalDateTime registeredAt,
            Integer registrationType,
            String registrationTypeLabel,
            boolean paid,
            String paymentStatus) {
    }

    public record EnrollmentsResponse(
            int totalCredits,
            int paidCount,
            int unpaidCount,
            List<EnrollmentItem> items) {
    }

    public record StudentGradeItem(
            UUID registrationId,
            UUID sectionId,
            String sectionCode,
            String courseCode,
            String courseName,
            Integer credits,
            UUID semesterId,
            String semesterName,
            BigDecimal attendance,
            BigDecimal regular,
            BigDecimal midterm,
            BigDecimal exam,
            int attendanceWeight,
            int regularWeight,
            int midtermWeight,
            int examWeight,
            boolean isLocked,
            BigDecimal score,
            String letterGrade,
            BigDecimal gpaValue,
            Boolean passed,
            String passStatus) {
    }

    public record StudentGradesResponse(
            BigDecimal semesterGpa,
            int gradedCredits,
            int totalCredits,
            List<StudentGradeItem> items) {
    }
}