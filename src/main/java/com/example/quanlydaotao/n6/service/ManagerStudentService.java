package com.example.quanlydaotao.n6.service;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.dto.RegistrationDtos.ManagerStudentRequest;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.ManagerStudentResponse;
import com.example.quanlydaotao.n6.entity.EmployeeLookup;
import com.example.quanlydaotao.n6.entity.ManagerStudent;
import com.example.quanlydaotao.n6.entity.StudentLookup;
import com.example.quanlydaotao.n6.repository.EmployeeLookupRepository;
import com.example.quanlydaotao.n6.repository.ManagerStudentRepository;
import com.example.quanlydaotao.n6.repository.StudentLookupRepository;

@Service
public class ManagerStudentService {

    private static final ZoneId BUSINESS_TIME_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ManagerStudentRepository managerRepository;
    private final StudentLookupRepository studentRepository;
    private final EmployeeLookupRepository employeeRepository;

    public ManagerStudentService(
            ManagerStudentRepository managerRepository,
            StudentLookupRepository studentRepository,
            EmployeeLookupRepository employeeRepository) {
        this.managerRepository = managerRepository;
        this.studentRepository = studentRepository;
        this.employeeRepository = employeeRepository;
    }

    @Transactional(readOnly = true)
    public List<ManagerStudentResponse> list() {
        return managerRepository.findByDeletedAtIsNullOrderByCreatedAtDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ManagerStudentResponse assign(ManagerStudentRequest request) {
        StudentLookup student = studentRepository.findByIdForUpdate(request.studentId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy sinh viên."));
        EmployeeLookup manager = findManager(request.managerId());
        LocalDate today = LocalDate.now(BUSINESS_TIME_ZONE);
        if (request.validFrom() == null || !request.validFrom().equals(today)
                || (request.validUntil() != null && request.validUntil().isBefore(today))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Phân công mới có hiệu lực từ hôm nay; ngày kết thúc phải bằng hoặc sau ngày bắt đầu.");
        }
        boolean primary = Boolean.TRUE.equals(request.isPrimary());
        if (primary && request.roleType() != 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chỉ cố vấn học tập mới được đặt làm cố vấn chính.");
        }

        for (ManagerStudent existing : managerRepository.findByStudentIdAndDeletedAtIsNull(student.getId())) {
            LocalDate existingStart = existing.getCreatedAt() == null
                    ? null
                    : existing.getCreatedAt().toLocalDate();
            if (!overlaps(today, request.validUntil(), existingStart, existing.getValidUntil())) {
                continue;
            }
            if (existing.getManagerId().equals(manager.getId())
                    && existing.getRoleType().equals(request.roleType())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Phân công cùng sinh viên, cán bộ và vai trò đã tồn tại trong khoảng thời gian này.");
            }
            if (primary && existing.getRoleType() == 1 && Boolean.TRUE.equals(existing.getIsPrimary())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Sinh viên đã có cố vấn chính trong khoảng thời gian này.");
            }
        }

        ManagerStudent assignment = new ManagerStudent();
        assignment.setStudentId(student.getId());
        assignment.setManagerId(manager.getId());
        assignment.setRoleType(request.roleType());
        assignment.setIsPrimary(primary);
        assignment.setCreatedAt(LocalDateTime.now(BUSINESS_TIME_ZONE));
        assignment.setValidUntil(request.validUntil());
        return toResponse(managerRepository.save(assignment));
    }

    @Transactional
    public void delete(UUID id) {
        ManagerStudent assignment = managerRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy phân công."));
        assignment.setDeletedAt(LocalDateTime.now());
        managerRepository.save(assignment);
    }

    private ManagerStudentResponse toResponse(ManagerStudent assignment) {
        StudentLookup student = findStudent(assignment.getStudentId());
        EmployeeLookup manager = findManager(assignment.getManagerId());
        return new ManagerStudentResponse(
                assignment.getId(),
                student.getId(),
                student.getCode(),
                student.getFullName(),
                manager.getId(),
                manager.getCode(),
                manager.getFullName(),
                assignment.getRoleType(),
                assignment.getIsPrimary(),
                assignment.getCreatedAt() == null ? null : assignment.getCreatedAt().toLocalDate(),
                assignment.getValidUntil());
    }

    private StudentLookup findStudent(UUID id) {
        return studentRepository.findFirstById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy sinh viên."));
    }

    private EmployeeLookup findManager(UUID id) {
        return employeeRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy cán bộ."));
    }

    private static boolean overlaps(
            LocalDate firstStart,
            LocalDate firstEnd,
            LocalDate secondStart,
            LocalDate secondEnd) {
        LocalDate normalizedSecondStart = secondStart == null ? LocalDate.MIN : secondStart;
        return (firstEnd == null || !firstEnd.isBefore(normalizedSecondStart))
                && (secondEnd == null || !secondEnd.isBefore(firstStart));
    }
}
