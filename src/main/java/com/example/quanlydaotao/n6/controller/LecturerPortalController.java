package com.example.quanlydaotao.n6.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.dto.AuthDtos.LecturerPortalProfileResponse;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.ExportFile;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.SectionItem;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.SectionStudentsResponse;
import com.example.quanlydaotao.n6.entity.EmployeeLookup;
import com.example.quanlydaotao.n6.repository.EcourseSectionRepository;
import com.example.quanlydaotao.n6.repository.EmployeeLookupRepository;
import com.example.quanlydaotao.n6.security.AppUserPrincipal;
import com.example.quanlydaotao.n6.service.LecturerPortalService;

@RestController
@RequestMapping("/api/lecturer")
public class LecturerPortalController {

    private final EmployeeLookupRepository employeeRepository;
    private final EcourseSectionRepository sectionRepository;
    private final LecturerPortalService portalService;

    public LecturerPortalController(
            EmployeeLookupRepository employeeRepository,
            EcourseSectionRepository sectionRepository,
            LecturerPortalService portalService) {
        this.employeeRepository = employeeRepository;
        this.sectionRepository = sectionRepository;
        this.portalService = portalService;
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

    /** Các lớp học phần giảng viên đang đăng nhập phụ trách (lọc tùy chọn theo học kỳ). */
    @GetMapping("/sections")
    public List<SectionItem> mySections(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @RequestParam(required = false) UUID semesterId) {
        return portalService.listSections(requireEmployeeId(principal), semesterId);
    }

    /** Danh sách sinh viên của một lớp mình phụ trách (không có thông tin học phí). */
    @GetMapping("/sections/{id}/students")
    public SectionStudentsResponse sectionStudents(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id) {
        return portalService.listStudents(requireEmployeeId(principal), id);
    }

    /** Xuất Excel danh sách sinh viên của lớp. */
    @GetMapping("/sections/{id}/students/export")
    public ResponseEntity<byte[]> exportSectionStudents(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id) {
        ExportFile file = portalService.exportStudents(requireEmployeeId(principal), id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.fileName()).build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(file.content());
    }

    private UUID requireEmployeeId(AppUserPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Chưa đăng nhập.");
        }
        if (principal.getEmployeeId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Tài khoản chưa liên kết với hồ sơ giảng viên.");
        }
        return principal.getEmployeeId();
    }
}