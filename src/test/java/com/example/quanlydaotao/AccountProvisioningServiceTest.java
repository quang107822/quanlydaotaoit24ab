package com.example.quanlydaotao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.QuanlydaotaoApplication;
import com.example.quanlydaotao.n6.dto.AccountDtos.GenerateResult;
import com.example.quanlydaotao.n6.entity.AppUser;
import com.example.quanlydaotao.n6.entity.EcourseSection;
import com.example.quanlydaotao.n6.entity.EmployeeLookup;
import com.example.quanlydaotao.n6.entity.Role;
import com.example.quanlydaotao.n6.entity.StudentLookup;
import com.example.quanlydaotao.n6.repository.AppUserRepository;
import com.example.quanlydaotao.n6.repository.EcourseSectionRepository;
import com.example.quanlydaotao.n6.service.AccountProvisioningService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@SpringBootTest(classes = QuanlydaotaoApplication.class)
@ActiveProfiles("test")
@Transactional
class AccountProvisioningServiceTest {

    @Autowired
    AccountProvisioningService service;
    @Autowired
    AppUserRepository appUserRepository;
    @Autowired
    EcourseSectionRepository sectionRepository;
    @Autowired
    PasswordEncoder passwordEncoder;
    @PersistenceContext
    EntityManager em;

    private EmployeeLookup newEmployee(String code, String name, String email) {
        EmployeeLookup e = new EmployeeLookup();
        e.setId(UUID.randomUUID());
        e.setCode(code);
        e.setFullName(name);
        e.setEmail(email);
        em.persist(e);
        return e;
    }

    private StudentLookup newStudent(String code, String name, String email) {
        StudentLookup s = new StudentLookup();
        s.setId(UUID.randomUUID());
        s.setCode(code);
        s.setFullName(name);
        s.setEmail(email);
        em.persist(s);
        return s;
    }

    private void assign(UUID lecturerId, String sectionCode) {
        EcourseSection s = new EcourseSection();
        s.setCourseId(UUID.randomUUID());
        s.setSemesterId(UUID.randomUUID());
        s.setLecturerId(lecturerId);
        s.setCode(sectionCode);
        s.setCourseCode("MH-" + sectionCode);
        s.setCourseName("Môn " + sectionCode);
        s.setCredits(3);
        s.setMaxCapacity(40);
        s.setCurrentEnrolled(0);
        sectionRepository.save(s);
    }

    @Test
    void chiCapChoGiangVienDuocPhanCong() {
        EmployeeLookup assigned = newEmployee("GVT1", "Giảng viên Một", "gvt1@example.com");
        newEmployee("GVT2", "Nhân viên không dạy", "gvt2@example.com");
        assign(assigned.getId(), "AC-1");

        GenerateResult r = service.generate(Role.LECTURER, true);

        assertEquals(1, r.created());
        AppUser u = appUserRepository.findByEmailIgnoreCase("gvt1@example.com").orElseThrow();
        assertEquals(Role.LECTURER, u.getRole());
        assertEquals(assigned.getId(), u.getEmployeeId());
        assertTrue(u.isMustChangePassword());
        assertTrue(passwordEncoder.matches("GVT1", u.getPassword()));
    }

    @Test
    void emailTrungHoacTrongDungEmailMacDinh() {
        newStudent("SVA1", "Sinh viên 1", "same@x.com");
        newStudent("SVA2", "Sinh viên 2", "same@x.com"); // trùng
        newStudent("SVA3", "Sinh viên 3", null);          // trống

        GenerateResult r = service.generate(Role.STUDENT, true);

        assertEquals(3, r.created());
        assertTrue(appUserRepository.existsByEmailIgnoreCase("same@x.com"));
        assertTrue(appUserRepository.existsByEmailIgnoreCase("sva2@school.edu.vn"));
        assertTrue(appUserRepository.existsByEmailIgnoreCase("sva3@school.edu.vn"));
    }

    @Test
    void chayLaiKhongTaoTrung() {
        newStudent("SVB1", "Sinh viên B1", "b1@x.com");

        service.generate(Role.STUDENT, true);
        GenerateResult second = service.generate(Role.STUDENT, true);

        assertEquals(0, second.created());
        assertEquals(1, second.skippedExisting());
    }

    @Test
    void datLaiMatKhauVeMaMacDinh() {
        newStudent("SVC1", "Sinh viên C1", "c1@x.com");
        service.generate(Role.STUDENT, true);
        AppUser u = appUserRepository.findByEmailIgnoreCase("c1@x.com").orElseThrow();
        u.setPassword(passwordEncoder.encode("mat-khau-khac"));
        u.setMustChangePassword(false);
        appUserRepository.save(u);

        service.resetPassword(u.getId());

        AppUser after = appUserRepository.findById(u.getId()).orElseThrow();
        assertTrue(passwordEncoder.matches("SVC1", after.getPassword()));
        assertTrue(after.isMustChangePassword());
    }

    @Test
    void khongCapHangLoatChoAdmin() {
        assertThrows(ResponseStatusException.class, () -> service.generate(Role.ADMIN, true));
    }
}