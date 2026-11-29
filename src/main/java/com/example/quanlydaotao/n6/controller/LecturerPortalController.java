package com.example.quanlydaotao.n6.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.dto.AuthDtos.LecturerPortalProfileResponse;
import com.example.quanlydaotao.n6.entity.EmployeeLookup;
import com.example.quanlydaotao.n6.repository.EcourseSectionRepository;
import com.example.quanlydaotao.n6.repository.EmployeeLookupRepository;
import com.example.quanlydaotao.n6.security.AppUserPrincipal;

@RestController
@RequestMapping("/api/lecturer")
public class LecturerPortalController {

    private final EmployeeLookupRepository employeeRepository;
    private final EcourseSectionRepository sectionRepository;

    public LecturerPortalController(
            EmployeeLookupRepository employeeRepository,
            EcourseSectionRepository sectionRepository) {
        this.employeeRepository = employeeRepository;
        this.sectionRepository = sectionRepository;
    }

    /**
     * Trả thông tin hồ sơ giảng viên dựa trên danh tính trong session (không nhận lecturerId từ client).
     */
    @GetMapping("/me")
    public LecturerPortalProfileResponse getMyProfile(@AuthenticationPrincipal AppUserPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Chưa đăng nhập.");
        }

        EmployeeLookup employee = principal.getEmployeeId() == null
                ? null
                : employeeRepository.findByIdAndDeletedAtIsNull(principal.getEmployeeId()).orElse(null);

        long sectionCount = principal.getEmployeeId() == null
                ? 0L
                : sectionRepository.countByLecturerIdAndDeletedAtIsNull(principal.getEmployeeId());

        return new LecturerPortalProfileResponse(
                principal.getId(),
                principal.getEmail(),
                principal.getFullName(),
                principal.getEmployeeId(),
                employee != null ? employee.getCode() : null,
                employee != null ? employee.getFullName() : principal.getFullName(),
                sectionCount
        );
    }
}
