package com.example.quanlydaotao.n6.dto;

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
}