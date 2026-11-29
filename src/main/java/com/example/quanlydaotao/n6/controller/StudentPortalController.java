package com.example.quanlydaotao.n6.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.dto.AuthDtos.StudentPortalProfileResponse;
import com.example.quanlydaotao.n6.entity.StudentLookup;
import com.example.quanlydaotao.n6.repository.StudentLookupRepository;
import com.example.quanlydaotao.n6.security.AppUserPrincipal;

@RestController
@RequestMapping("/api/student")
public class StudentPortalController {

    private final StudentLookupRepository studentRepository;

    public StudentPortalController(StudentLookupRepository studentRepository) {
        this.studentRepository = studentRepository;
    }

    /**
     * Trả thông tin hồ sơ sinh viên dựa trên danh tính trong session (không nhận studentId từ client).
     */
    @GetMapping("/me")
    public StudentPortalProfileResponse getMyProfile(@AuthenticationPrincipal AppUserPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Chưa đăng nhập.");
        }

        StudentLookup student = principal.getStudentId() == null
                ? null
                : studentRepository.findFirstById(principal.getStudentId()).orElse(null);

        return new StudentPortalProfileResponse(
                principal.getId(),
                principal.getEmail(),
                principal.getFullName(),
                principal.getStudentId(),
                student != null ? student.getCode() : null,
                student != null ? student.getFullName() : principal.getFullName()
        );
    }
}
