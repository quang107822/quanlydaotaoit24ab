package com.example.quanlydaotao.n6.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.ScheduleItem;

import jakarta.validation.constraints.NotNull;

public final class StudentRegistrationDtos {

    private StudentRegistrationDtos() {
    }

    /** Đợt đăng ký đang mở mà sinh viên được tham gia. */
    public record PeriodInfo(
            UUID id,
            String name,
            LocalDateTime startTime,
            LocalDateTime endTime,
            int creditLimit,
            int registeredCredits) {
    }

    public record OpenSectionItem(
            UUID id,
            String code,
            String courseCode,
            String courseName,
            Integer credits,
            UUID semesterId,
            String semesterName,
            UUID periodId,
            Integer enrolled,
            Integer capacity,
            boolean full,
            String lecturerCode,
            String lecturerName,
            List<ScheduleItem> schedules,
            boolean registered,
            UUID registrationId,
            boolean canRegister) {
    }

    public record OpenSectionsResponse(List<PeriodInfo> periods, List<OpenSectionItem> sections) {
    }

    /** Chỉ gửi mã lớp, mọi thứ khác (sinh viên, đợt, loại đăng ký) do server quyết định. */
    public record RegisterRequest(@NotNull(message = "Thiếu mã lớp học phần.") UUID sectionId) {
    }

    public record RegistrationResult(
            UUID registrationId,
            UUID sectionId,
            String sectionCode,
            int registeredCredits,
            int creditLimit,
            String message) {
    }
}