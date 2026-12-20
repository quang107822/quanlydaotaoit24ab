package com.example.quanlydaotao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.QuanlydaotaoApplication;
import com.example.quanlydaotao.n6.dto.StudentRegistrationDtos.OpenSectionItem;
import com.example.quanlydaotao.n6.dto.StudentRegistrationDtos.OpenSectionsResponse;
import com.example.quanlydaotao.n6.dto.StudentRegistrationDtos.RegistrationResult;
import com.example.quanlydaotao.n6.entity.CourseRegistration;
import com.example.quanlydaotao.n6.entity.EcourseSection;
import com.example.quanlydaotao.n6.entity.ListStudent;
import com.example.quanlydaotao.n6.entity.RegistrationPeriod;
import com.example.quanlydaotao.n6.entity.SectionSchedule;
import com.example.quanlydaotao.n6.repository.CourseRegistrationRepository;
import com.example.quanlydaotao.n6.repository.EcourseSectionRepository;
import com.example.quanlydaotao.n6.repository.ListStudentRepository;
import com.example.quanlydaotao.n6.repository.RegistrationPeriodRepository;
import com.example.quanlydaotao.n6.service.StudentRegistrationService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@SpringBootTest(classes = QuanlydaotaoApplication.class)
@ActiveProfiles("test")
@Transactional
class StudentRegistrationServiceTest {

    @Autowired
    StudentRegistrationService service;
    @Autowired
    EcourseSectionRepository sectionRepository;
    @Autowired
    RegistrationPeriodRepository periodRepository;
    @Autowired
    ListStudentRepository listStudentRepository;
    @Autowired
    CourseRegistrationRepository registrationRepository;
    @PersistenceContext
    EntityManager em;

    private final UUID semesterId = UUID.randomUUID();
    private final UUID studentA = UUID.randomUUID();
    private final UUID studentB = UUID.randomUUID();

    private RegistrationPeriod newPeriod(boolean open) {
        RegistrationPeriod p = new RegistrationPeriod();
        p.setName("Đợt thử");
        p.setSemesterId(semesterId);
        p.setStartTime(LocalDateTime.now().minusHours(1));
        p.setEndTime(LocalDateTime.now().plusHours(1));
        p.setIsOpen(open);
        p.setIsActive(true);
        return periodRepository.save(p);
    }

    private void allow(RegistrationPeriod period, UUID studentId, Integer maxCredits) {
        ListStudent ls = new ListStudent();
        ls.setRegistrationPeriodId(period.getId());
        ls.setStudentId(studentId);
        ls.setMaxAllowedCredits(maxCredits);
        listStudentRepository.save(ls);
    }

    private EcourseSection newSection(String code, UUID courseId, int credits, int capacity) {
        EcourseSection s = new EcourseSection();
        s.setCourseId(courseId);
        s.setSemesterId(semesterId);
        s.setCode(code);
        s.setCourseCode("MH-" + code);
        s.setCourseName("Môn " + code);
        s.setCredits(credits);
        s.setMaxCapacity(capacity);
        s.setCurrentEnrolled(0);
        return sectionRepository.save(s);
    }

    private void addSchedule(EcourseSection s, int day, int start, int end) {
        SectionSchedule c = new SectionSchedule();
        c.setId(UUID.randomUUID());
        c.setCourseSectionId(s.getId());
        c.setDayOfWeek(day);
        c.setStartPeriod(start);
        c.setEndPeriod(end);
        em.persist(c);
    }

    private HttpStatus statusOf(Runnable action) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action::run);
        return HttpStatus.valueOf(ex.getStatusCode().value());
    }

    @Test
    void dangKyThanhCong() {
        RegistrationPeriod p = newPeriod(true);
        allow(p, studentA, null);
        EcourseSection s = newSection("R-1", UUID.randomUUID(), 3, 40);

        RegistrationResult res = service.register(studentA, s.getId());

        assertEquals(3, res.registeredCredits());
        assertEquals(1, sectionRepository.findById(s.getId()).orElseThrow().getCurrentEnrolled());
        CourseRegistration reg = registrationRepository.findById(res.registrationId()).orElseThrow();
        assertEquals(1, reg.getStatus());
        assertEquals(1, reg.getRegistrationType());
        assertFalse(reg.getIsPaid());
    }

    @Test
    void lopDayChuyenTrangThai4VaKhongDangKyThem() {
        RegistrationPeriod p = newPeriod(true);
        allow(p, studentA, null);
        allow(p, studentB, null);
        EcourseSection s = newSection("R-2", UUID.randomUUID(), 3, 1);

        service.register(studentA, s.getId());

        assertEquals(4, sectionRepository.findById(s.getId()).orElseThrow().getStatus());
        assertEquals(HttpStatus.CONFLICT, statusOf(() -> service.register(studentB, s.getId())));
    }

    @Test
    void ngoaiDotDangKyBiChan() {
        RegistrationPeriod p = newPeriod(false); // đợt đang đóng
        allow(p, studentA, null);
        EcourseSection s = newSection("R-3", UUID.randomUUID(), 3, 40);

        assertEquals(HttpStatus.CONFLICT, statusOf(() -> service.register(studentA, s.getId())));
    }

    @Test
    void khongCoTrongDanhSachDuDieuKienBiChan() {
        newPeriod(true);
        EcourseSection s = newSection("R-4", UUID.randomUUID(), 3, 40);

        assertEquals(HttpStatus.FORBIDDEN, statusOf(() -> service.register(studentA, s.getId())));
    }

    @Test
    void khongDangKyTrungLopHoacCungMon() {
        RegistrationPeriod p = newPeriod(true);
        allow(p, studentA, null);
        UUID course = UUID.randomUUID();
        EcourseSection s1 = newSection("R-5A", course, 3, 40);
        EcourseSection s2 = newSection("R-5B", course, 3, 40); // cùng môn, khác lớp

        service.register(studentA, s1.getId());

        assertEquals(HttpStatus.CONFLICT, statusOf(() -> service.register(studentA, s1.getId())));
        assertEquals(HttpStatus.CONFLICT, statusOf(() -> service.register(studentA, s2.getId())));
    }

    @Test
    void khongVuotHanMucTinChi() {
        RegistrationPeriod p = newPeriod(true);
        allow(p, studentA, 5); // hạn mức riêng 5 tín chỉ
        EcourseSection s1 = newSection("R-6A", UUID.randomUUID(), 3, 40);
        EcourseSection s2 = newSection("R-6B", UUID.randomUUID(), 3, 40);

        service.register(studentA, s1.getId());

        assertEquals(HttpStatus.CONFLICT, statusOf(() -> service.register(studentA, s2.getId())));
    }

    @Test
    void khongTrungLich() {
        RegistrationPeriod p = newPeriod(true);
        allow(p, studentA, null);
        EcourseSection s1 = newSection("R-7A", UUID.randomUUID(), 3, 40);
        EcourseSection s2 = newSection("R-7B", UUID.randomUUID(), 3, 40);
        addSchedule(s1, 3, 1, 3);
        addSchedule(s2, 3, 3, 5); // cùng thứ 3, tiết 3 giao nhau

        service.register(studentA, s1.getId());

        assertEquals(HttpStatus.CONFLICT, statusOf(() -> service.register(studentA, s2.getId())));
    }

    @Test
    void huyDangKyTraLaiChoVaTrangThai() {
        RegistrationPeriod p = newPeriod(true);
        allow(p, studentA, null);
        EcourseSection s = newSection("R-8", UUID.randomUUID(), 3, 1);
        RegistrationResult res = service.register(studentA, s.getId());
        assertEquals(4, sectionRepository.findById(s.getId()).orElseThrow().getStatus());

        service.cancel(studentA, res.registrationId());

        EcourseSection after = sectionRepository.findById(s.getId()).orElseThrow();
        assertEquals(0, after.getCurrentEnrolled());
        assertEquals(1, after.getStatus());
        assertEquals(2, registrationRepository.findById(res.registrationId()).orElseThrow().getStatus());
    }

    @Test
    void khongHuyDangKyCuaNguoiKhac() {
        RegistrationPeriod p = newPeriod(true);
        allow(p, studentA, null);
        allow(p, studentB, null);
        EcourseSection s = newSection("R-9", UUID.randomUUID(), 3, 40);
        RegistrationResult res = service.register(studentA, s.getId());

        assertEquals(HttpStatus.NOT_FOUND, statusOf(() -> service.cancel(studentB, res.registrationId())));
    }

    @Test
    void danhSachLopDangMoDanhDauLopDaDangKy() {
        RegistrationPeriod p = newPeriod(true);
        allow(p, studentA, null);
        EcourseSection s1 = newSection("R-10A", UUID.randomUUID(), 3, 40);
        EcourseSection s2 = newSection("R-10B", UUID.randomUUID(), 3, 40);
        service.register(studentA, s1.getId());

        OpenSectionsResponse res = service.listOpenSections(studentA, null, null);

        assertEquals(1, res.periods().size());
        assertEquals(2, res.sections().size());
        OpenSectionItem first = res.sections().stream().filter(i -> i.id().equals(s1.getId())).findFirst().orElseThrow();
        OpenSectionItem second = res.sections().stream().filter(i -> i.id().equals(s2.getId())).findFirst().orElseThrow();
        assertTrue(first.registered());
        assertFalse(first.canRegister());
        assertTrue(second.canRegister());
    }

    @Test
    void sinhVienKhongDuDieuKienKhongThayLop() {
        newPeriod(true);
        newSection("R-11", UUID.randomUUID(), 3, 40);

        OpenSectionsResponse res = service.listOpenSections(studentA, null, null);

        assertTrue(res.periods().isEmpty());
        assertTrue(res.sections().isEmpty());
    }
}