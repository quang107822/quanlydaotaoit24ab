package com.example.quanlydaotao.n6.dto;

import java.util.UUID;

import com.example.quanlydaotao.n6.entity.Role;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            String email,
            String password,
            Role role) {
    }

    public record ChangePasswordRequest(
            String oldPassword,
            String newPassword) {
    }

    public record UserProfileResponse(
            UUID id,
            String email,
            String fullName,
            Role role,
            String redirectUrl,
            UUID studentId,
            String studentCode,
            UUID employeeId,
            String employeeCode) {
    }

    public record StudentPortalProfileResponse(
            UUID userId,
            String email,
            String fullName,
            UUID studentId,
            String studentCode,
            String studentName) {
    }

    public record LecturerPortalProfileResponse(
            UUID userId,
            String email,
            String fullName,
            UUID employeeId,
            String employeeCode,
            String employeeName,
            long assignedSectionCount) {
    }
}
