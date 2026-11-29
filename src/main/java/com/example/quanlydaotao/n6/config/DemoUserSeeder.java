package com.example.quanlydaotao.n6.config;

import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.example.quanlydaotao.n6.entity.AppUser;
import com.example.quanlydaotao.n6.entity.EcourseSection;
import com.example.quanlydaotao.n6.entity.EmployeeLookup;
import com.example.quanlydaotao.n6.entity.Role;
import com.example.quanlydaotao.n6.entity.StudentLookup;
import com.example.quanlydaotao.n6.repository.AppUserRepository;
import com.example.quanlydaotao.n6.repository.EcourseSectionRepository;
import com.example.quanlydaotao.n6.repository.EmployeeLookupRepository;
import com.example.quanlydaotao.n6.repository.StudentLookupRepository;

/**
 * Khởi tạo 3 tài khoản demo phục vụ kiểm thử nhanh cho 3 cổng.
 * LƯU Ý BẢO MẬT: Đây là dữ liệu demo, cần vô hiệu hóa hoặc xóa bỏ khi deploy production.
 */
@Component
@Profile("!test")
public class DemoUserSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoUserSeeder.class);

    private final AppUserRepository appUserRepository;
    private final EmployeeLookupRepository employeeRepository;
    private final StudentLookupRepository studentRepository;
    private final EcourseSectionRepository sectionRepository;
    private final PasswordEncoder passwordEncoder;

    public DemoUserSeeder(
            AppUserRepository appUserRepository,
            EmployeeLookupRepository employeeRepository,
            StudentLookupRepository studentRepository,
            EcourseSectionRepository sectionRepository,
            PasswordEncoder passwordEncoder) {
        this.appUserRepository = appUserRepository;
        this.employeeRepository = employeeRepository;
        this.studentRepository = studentRepository;
        this.sectionRepository = sectionRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        seedAdmin();
        seedLecturer();
        seedStudent();
    }

    private void seedAdmin() {
        String email = "admin@school.edu.vn";
        if (appUserRepository.existsByEmailIgnoreCase(email)) {
            return;
        }
        AppUser admin = new AppUser();
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode("Admin@123"));
        admin.setFullName("Phòng Đào tạo");
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        appUserRepository.save(admin);
        log.info("Đã tạo tài khoản demo ADMIN: {}", email);
    }

    private void seedLecturer() {
        String email = "teacher@school.edu.vn";
        if (appUserRepository.existsByEmailIgnoreCase(email)) {
            return;
        }

        // Ưu tiên chọn giảng viên đang phụ trách ít nhất 1 lớp học phần trong DB
        EmployeeLookup linkedLecturer = null;
        Optional<EcourseSection> assignedSection = sectionRepository
                .findFirstByLecturerIdIsNotNullAndDeletedAtIsNullOrderByCreatedAtAsc();
        if (assignedSection.isPresent()) {
            UUID lecturerId = assignedSection.get().getLecturerId();
            linkedLecturer = employeeRepository.findByIdAndDeletedAtIsNull(lecturerId).orElse(null);
        }
        if (linkedLecturer == null) {
            linkedLecturer = employeeRepository.findByDeletedAtIsNullOrderByCodeAsc()
                    .stream()
                    .findFirst()
                    .orElse(null);
        }

        AppUser lecturer = new AppUser();
        lecturer.setEmail(email);
        lecturer.setPassword(passwordEncoder.encode("Teacher@123"));
        lecturer.setRole(Role.LECTURER);
        lecturer.setEnabled(true);
        if (linkedLecturer != null) {
            lecturer.setEmployeeId(linkedLecturer.getId());
            lecturer.setFullName(linkedLecturer.getFullName());
        } else {
            lecturer.setFullName("Giảng viên Mẫu");
        }
        appUserRepository.save(lecturer);
        log.info("Đã tạo tài khoản demo LECTURER: {} (employeeId={})", email, lecturer.getEmployeeId());
    }

    private void seedStudent() {
        String email = "student@school.edu.vn";
        if (appUserRepository.existsByEmailIgnoreCase(email)) {
            return;
        }

        StudentLookup linkedStudent = studentRepository.findAllByOrderByCodeAsc()
                .stream()
                .findFirst()
                .orElse(null);

        AppUser student = new AppUser();
        student.setEmail(email);
        student.setPassword(passwordEncoder.encode("Student@123"));
        student.setRole(Role.STUDENT);
        student.setEnabled(true);
        if (linkedStudent != null) {
            student.setStudentId(linkedStudent.getId());
            student.setFullName(linkedStudent.getFullName());
        } else {
            student.setFullName("Sinh viên Mẫu");
        }
        appUserRepository.save(student);
        log.info("Đã tạo tài khoản demo STUDENT: {} (studentId={})", email, student.getStudentId());
    }
}
