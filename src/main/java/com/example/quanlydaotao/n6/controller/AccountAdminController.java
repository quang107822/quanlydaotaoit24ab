package com.example.quanlydaotao.n6.controller;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.quanlydaotao.n6.dto.AccountDtos.AccountItem;
import com.example.quanlydaotao.n6.dto.AccountDtos.GenerateResult;
import com.example.quanlydaotao.n6.entity.Role;
import com.example.quanlydaotao.n6.service.AccountProvisioningService;

/** Quản lý tài khoản (chỉ ADMIN, đã được SecurityConfig khóa ở /api/admin/**). */
@RestController
@RequestMapping("/api/admin/accounts")
public class AccountAdminController {

    private final AccountProvisioningService service;

    public AccountAdminController(AccountProvisioningService service) {
        this.service = service;
    }

    /** Cấp tài khoản hàng loạt. type = LECTURER | STUDENT. onlyAssigned chỉ áp dụng cho LECTURER. */
    @PostMapping("/generate")
    public GenerateResult generate(
            @RequestParam Role type,
            @RequestParam(defaultValue = "true") boolean onlyAssigned) {
        return service.generate(type, onlyAssigned);
    }

    @PostMapping("/{id}/reset-password")
    public Map<String, String> resetPassword(@PathVariable UUID id) {
        service.resetPassword(id);
        return Map.of("message", "Đã đặt lại mật khẩu về mặc định (mã hồ sơ). Người dùng phải đổi mật khẩu khi đăng nhập.");
    }

    @GetMapping
    public List<AccountItem> list(
            @RequestParam(required = false) Role role,
            @RequestParam(defaultValue = "") String keyword) {
        return service.list(role, keyword);
    }
}