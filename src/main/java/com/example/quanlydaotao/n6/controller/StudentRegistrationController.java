package com.example.quanlydaotao.n6.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.dto.StudentRegistrationDtos.OpenSectionsResponse;
import com.example.quanlydaotao.n6.dto.StudentRegistrationDtos.RegisterRequest;
import com.example.quanlydaotao.n6.dto.StudentRegistrationDtos.RegistrationResult;
import com.example.quanlydaotao.n6.security.AppUserPrincipal;
import com.example.quanlydaotao.n6.service.StudentRegistrationService;

import jakarta.validation.Valid;

/** Sinh viên tự đăng ký / hủy lớp. Danh tính lấy từ session, không nhận studentId từ client. */
@RestController
@RequestMapping("/api/student")
public class StudentRegistrationController {

    private final StudentRegistrationService service;

    public StudentRegistrationController(StudentRegistrationService service) {
        this.service = service;
    }

    @GetMapping("/open-sections")
    public OpenSectionsResponse openSections(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @RequestParam(required = false) UUID semesterId,
            @RequestParam(defaultValue = "") String keyword) {
        return service.listOpenSections(requireStudentId(principal), semesterId, keyword);
    }

    @PostMapping("/registrations")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResult register(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Valid @RequestBody RegisterRequest request) {
        return service.register(requireStudentId(principal), request.sectionId());
    }

    @DeleteMapping("/registrations/{id}")
    public RegistrationResult cancel(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id) {
        return service.cancel(requireStudentId(principal), id);
    }

    private UUID requireStudentId(AppUserPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Chưa đăng nhập.");
        }
        if (principal.getStudentId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Tài khoản chưa liên kết với hồ sơ sinh viên.");
        }
        return principal.getStudentId();
    }
}