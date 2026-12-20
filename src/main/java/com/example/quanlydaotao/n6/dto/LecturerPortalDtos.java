package com.example.quanlydaotao.n6.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public final class LecturerPortalDtos {

    private LecturerPortalDtos() {
    }

    /** Một dòng lịch học của lớp. */
    public record ScheduleItem(Integer dayOfWeek, Integer startPeriod, Integer endPeriod, String text) {
    }

    /** Lớp học phần mà giảng viên phụ trách. */
    public record SectionItem(
            UUID id,
            String code,
            String courseCode,
            String courseName,
            Integer credits,
            UUID semesterId,
            String semesterName,
            Integer enrolled,
            Integer capacity,
            Integer status,
            List<ScheduleItem> schedules) {
    }

    /** Sinh viên trong lớp (cố ý KHÔNG có học phí / loại đăng ký). */
    public record StudentItem(UUID id, String code, String fullName) {
    }

    public record SectionStudentsResponse(
            UUID sectionId,
            String sectionCode,
            String courseName,
            List<StudentItem> students) {
    }

    public record ExportFile(String fileName, byte[] content) {
    }

    public record GradeItem(
            UUID registrationId,
            UUID studentId,
            String studentCode,
            String fullName,
            BigDecimal attendance,
            BigDecimal regular,
            BigDecimal midterm,
            BigDecimal exam,
            BigDecimal finalScore,
            boolean isLocked) {
    }

    public record SectionGradesResponse(
            UUID sectionId,
            String sectionCode,
            String courseName,
            int attendanceWeight,
            int regularWeight,
            int midtermWeight,
            int examWeight,
            List<GradeItem> students) {
    }

    public record GradeUpdateItem(
            UUID registrationId,
            BigDecimal attendance,
            BigDecimal regular,
            BigDecimal midterm,
            BigDecimal exam) {
    }

    public record GradeSaveResult(
            int updated,
            int deleted,
            int skippedCount,
            List<UUID> skippedLockedRegistrationIds,
            String message) {
    }

    public record WeightUpdateRequest(
            int attendanceWeight,
            int regularWeight,
            int midtermWeight,
            int examWeight) {
    }
}