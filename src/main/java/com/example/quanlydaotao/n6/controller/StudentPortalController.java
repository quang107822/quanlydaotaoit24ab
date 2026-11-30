package com.example.quanlydaotao.n6.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.dto.AuthDtos.StudentPortalProfileResponse;
import com.example.quanlydaotao.n6.dto.StudentPortalDtos.EnrollmentsResponse;
import com.example.quanlydaotao.n6.dto.StudentPortalDtos.StudentGradesResponse;
import com.example.quanlydaotao.n6.entity.StudentLookup;
import com.example.quanlydaotao.n6.repository.StudentLookupRepository;
import com.example.quanlydaotao.n6.security.AppUserPrincipal;
import com.example.quanlydaotao.n6.service.StudentGradeService;
import com.example.quanlydaotao.n6.service.StudentPortalService;

@RestController
@RequestMapping("/api/student")
public class StudentPortalController {

    private final StudentLookupRepository studentRepository;
    private final StudentPortalService portalService;
    private final StudentGradeService gradeService;

    public StudentPortalController(
            StudentLookupRepository studentRepository,
            StudentPortalService portalService,
            StudentGradeService gradeService) {
        this.studentRepository = studentRepository;
        this.portalService = portalService;
        this.gradeService = gradeService;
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

    /** Các lớp sinh viên đang đăng nhập đã ghi danh (lọc tùy chọn theo học kỳ). */
    @GetMapping("/enrollments")
    public EnrollmentsResponse myEnrollments(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @RequestParam(required = false) UUID semesterId) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Chưa đăng nhập.");
        }
        if (principal.getStudentId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Tài khoản chưa liên kết với hồ sơ sinh viên.");
        }
        return portalService.listEnrollments(principal.getStudentId(), semesterId);
    }

    /** Bảng điểm các lớp sinh viên đang đăng nhập đã ghi danh (lọc tùy chọn theo học kỳ). */
    @GetMapping("/grades")
    public StudentGradesResponse myGrades(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @RequestParam(name = "semester", required = false) UUID semester) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Chưa đăng nhập.");
        }
        if (principal.getStudentId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Tài khoản chưa liên kết với hồ sơ sinh viên.");
        }
        return gradeService.getGrades(principal.getStudentId(), semester);
    }
}