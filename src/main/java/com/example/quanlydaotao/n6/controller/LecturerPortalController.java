package com.example.quanlydaotao.n6.controller;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.dto.AuthDtos.LecturerPortalProfileResponse;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.ExportFile;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.GradeSaveResult;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.GradeUpdateItem;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.SectionGradesResponse;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.SectionItem;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.SectionStudentsResponse;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.WeightUpdateRequest;
import com.example.quanlydaotao.n6.entity.EmployeeLookup;
import com.example.quanlydaotao.n6.repository.EcourseSectionRepository;
import com.example.quanlydaotao.n6.repository.EmployeeLookupRepository;
import com.example.quanlydaotao.n6.security.AppUserPrincipal;
import com.example.quanlydaotao.n6.service.LecturerPortalService;
import com.example.quanlydaotao.n6.service.SectionGradeService;

@RestController
@RequestMapping("/api/lecturer")
public class LecturerPortalController {

    private final EmployeeLookupRepository employeeRepository;
    private final EcourseSectionRepository sectionRepository;
    private final LecturerPortalService portalService;
    private final SectionGradeService gradeService;

    public LecturerPortalController(
            EmployeeLookupRepository employeeRepository,
            EcourseSectionRepository sectionRepository,
            LecturerPortalService portalService,
            SectionGradeService gradeService) {
        this.employeeRepository = employeeRepository;
        this.sectionRepository = sectionRepository;
        this.portalService = portalService;
        this.gradeService = gradeService;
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

    /** Bảng điểm tổng kết của sinh viên ghi danh trong lớp. */
    @GetMapping("/sections/{id}/grades")
    public SectionGradesResponse sectionGrades(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id) {
        return gradeService.listGrades(requireEmployeeId(principal), id);
    }

    /** Lưu hàng loạt điểm tổng kết của lớp (bỏ qua dòng đã khóa). */
    @PutMapping("/sections/{id}/grades")
    public GradeSaveResult saveSectionGrades(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id,
            @RequestBody List<GradeUpdateItem> items) {
        return gradeService.saveGrades(requireEmployeeId(principal), principal.getId(), id, items);
    }

    /** Khóa toàn bộ điểm đã nhập của lớp. */
    @PostMapping("/sections/{id}/grades/lock")
    public Map<String, Object> lockSectionGrades(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id) {
        int locked = gradeService.lockGrades(requireEmployeeId(principal), id);
        return Map.of("locked", locked, "message", "Đã khóa " + locked + " điểm của lớp.");
    }

    /** Cập nhật tỷ lệ trọng số 4 cột điểm của lớp học phần. */
    @PutMapping("/sections/{sectionId}/weights")
    public Map<String, String> updateWeights(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID sectionId,
            @RequestBody WeightUpdateRequest request) {
        gradeService.updateWeights(
                requireEmployeeId(principal),
                sectionId,
                request.attendanceWeight(),
                request.regularWeight(),
                request.midtermWeight(),
                request.examWeight());
        return Map.of("message", "Đã cập nhật trọng số điểm thành công.");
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