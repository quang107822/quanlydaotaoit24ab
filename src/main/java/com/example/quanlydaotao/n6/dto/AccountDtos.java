package com.example.quanlydaotao.n6.dto;

import java.util.List;
import java.util.UUID;

import com.example.quanlydaotao.n6.entity.Role;

public final class AccountDtos {

    private AccountDtos() {
    }

    public record CreatedAccount(String code, String fullName, String email) {
    }

    public record GenerateResult(
            int created,
            int skippedExisting,
            int skippedNoCode,
            int failed,
            List<String> warnings,
            List<CreatedAccount> accounts) {
    }

    public record AccountItem(
            UUID id,
            String email,
            String fullName,
            Role role,
            boolean enabled,
            boolean mustChangePassword,
            UUID studentId,
            UUID employeeId) {
    }
}