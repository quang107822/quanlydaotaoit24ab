package com.example.quanlydaotao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.example.quanlydaotao.n6.QuanlydaotaoApplication;
import com.example.quanlydaotao.n6.dto.StudentPortalDtos.EnrollmentsResponse;
import com.example.quanlydaotao.n6.entity.CourseRegistration;
import com.example.quanlydaotao.n6.entity.EcourseSection;
import com.example.quanlydaotao.n6.repository.CourseRegistrationRepository;
import com.example.quanlydaotao.n6.repository.EcourseSectionRepository;
import com.example.quanlydaotao.n6.service.StudentPortalService;

@SpringBootTest(classes = QuanlydaotaoApplication.class)
@ActiveProfiles("test")
@Transactional
class StudentPortalServiceTest {

    @Autowired
    StudentPortalService service;
    @Autowired
    EcourseSectionRepository sectionRepository;
    @Autowired
    CourseRegistrationRepository registrationRepository;

    private final UUID studentA = UUID.randomUUID();
    private final UUID studentB = UUID.randomUUID();

    private EcourseSection newSection(String code, int credits) {
        EcourseSection s = new EcourseSection();
        s.setCourseId(UUID.randomUUID());
        s.setSemesterId(UUID.randomUUID());
        s.setLecturerId(null); // chưa phân công giảng viên
        s.setCode(code);
        s.setCourseCode("MH-" + code);
        s.setCourseName("Môn " + code);
        s.setCredits(credits);
        s.setMaxCapacity(40);
        s.setCurrentEnrolled(0);
        return sectionRepository.save(s);
    }

    private CourseRegistration enroll(UUID studentId, EcourseSection section, int status, boolean paid, Integer type) {
        CourseRegistration r = new CourseRegistration();
        r.setStudentId(studentId);
        r.setEcourseSectionId(section.getId());
        r.setStatus(status);
        r.setIsPaid(paid);
        r.setRegistrationType(type);
        return registrationRepository.save(r);
    }

    @Test
    void chiThayLopCuaChinhMinh() {
        EcourseSection s1 = newSection("S-A1", 3);
        EcourseSection s2 = newSection("S-B1", 2);
        enroll(studentA, s1, 1, false, 1);
        enroll(studentB, s2, 1, false, 1);

        EnrollmentsResponse res = service.listEnrollments(studentA, null);

        assertEquals(1, res.items().size());
        assertEquals("S-A1", res.items().get(0).sectionCode());
    }

    @Test
    void tinhTinChiVaHocPhiCuaMinh() {
        enroll(studentA, newSection("S-A2", 3), 1, true, 1);
        enroll(studentA, newSection("S-A3", 4), 1, false, 1);

        EnrollmentsResponse res = service.listEnrollments(studentA, null);

        assertEquals(7, res.totalCredits());
        assertEquals(1, res.paidCount());
        assertEquals(1, res.unpaidCount());
        assertEquals("Đã nộp", res.items().get(0).paymentStatus()); // S-A2 xếp trước theo mã lớp
    }

    @Test
    void khongHienGhiDanhDaHuy() {
        enroll(studentA, newSection("S-A4", 3), 2, false, 1); // status khác 1 = đã hủy

        assertTrue(service.listEnrollments(studentA, null).items().isEmpty());
    }

    @Test
    void lopChuaPhanCongGiangVienKhongLoi() {
        enroll(studentA, newSection("S-A5", 3), 1, false, 1);

        EnrollmentsResponse res = service.listEnrollments(studentA, null);

        assertNull(res.items().get(0).lecturerName());
        assertTrue(res.items().get(0).schedules().isEmpty());
    }

    @Test
    void nhanLoaiDangKy() {
        enroll(studentA, newSection("S-A6", 3), 1, false, null);
        enroll(studentA, newSection("S-A7", 3), 1, false, 2);

        EnrollmentsResponse res = service.listEnrollments(studentA, null);

        assertEquals("Học mới", res.items().get(0).registrationTypeLabel());
        assertEquals("Học lại / cải thiện", res.items().get(1).registrationTypeLabel());
    }

    @Test
    void sinhVienChuaGhiDanhTraRong() {
        EnrollmentsResponse res = service.listEnrollments(UUID.randomUUID(), null);

        assertEquals(0, res.totalCredits());
        assertTrue(res.items().isEmpty());
    }
}