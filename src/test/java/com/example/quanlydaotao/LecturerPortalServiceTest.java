package com.example.quanlydaotao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.ExportFile;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.SectionItem;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.SectionStudentsResponse;
import com.example.quanlydaotao.n6.entity.CourseRegistration;
import com.example.quanlydaotao.n6.entity.EcourseSection;
import com.example.quanlydaotao.n6.entity.StudentLookup;
import com.example.quanlydaotao.n6.repository.CourseRegistrationRepository;
import com.example.quanlydaotao.n6.repository.EcourseSectionRepository;
import com.example.quanlydaotao.n6.service.LecturerPortalService;

import com.example.quanlydaotao.n6.QuanlydaotaoApplication;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@SpringBootTest(classes = QuanlydaotaoApplication.class)
@ActiveProfiles("test")
@Transactional
class LecturerPortalServiceTest {

    @Autowired
    LecturerPortalService service;
    @Autowired
    EcourseSectionRepository sectionRepository;
    @Autowired
    CourseRegistrationRepository registrationRepository;
    @PersistenceContext
    EntityManager em;

    private final UUID lecturerA = UUID.randomUUID();
    private final UUID lecturerB = UUID.randomUUID();

    private EcourseSection newSection(UUID lecturerId, String code) {
        EcourseSection s = new EcourseSection();
        s.setCourseId(UUID.randomUUID());
        s.setSemesterId(UUID.randomUUID());
        s.setLecturerId(lecturerId);
        s.setCode(code);
        s.setCourseCode("MH-" + code);
        s.setCourseName("Môn " + code);
        s.setCredits(3);
        s.setMaxCapacity(40);
        s.setCurrentEnrolled(0);
        return sectionRepository.save(s);
    }

    private StudentLookup newStudent(String code, String name) {
        StudentLookup st = new StudentLookup();
        st.setId(UUID.randomUUID());
        st.setCode(code);
        st.setFullName(name);
        em.persist(st);
        return st;
    }

    private void enroll(EcourseSection section, StudentLookup student) {
        CourseRegistration r = new CourseRegistration();
        r.setStudentId(student.getId());
        r.setEcourseSectionId(section.getId());
        r.setStatus(1);
        registrationRepository.save(r);
    }

    @Test
    void chiThayLopCuaMinh() {
        newSection(lecturerA, "T-A1");
        newSection(lecturerA, "T-A2");
        newSection(lecturerB, "T-B1");

        List<SectionItem> mine = service.listSections(lecturerA, null);

        assertEquals(2, mine.size());
        assertTrue(mine.stream().allMatch(s -> s.code().startsWith("T-A")));
    }

    @Test
    void xemSinhVienLopNguoiKhacBi404() {
        EcourseSection other = newSection(lecturerB, "T-B2");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.listStudents(lecturerA, other.getId()));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());

        assertThrows(ResponseStatusException.class,
                () -> service.exportStudents(lecturerA, other.getId()));
    }

    @Test
    void layDanhSachSinhVienDungLop() {
        EcourseSection mine = newSection(lecturerA, "T-A3");
        EcourseSection another = newSection(lecturerA, "T-A4");
        StudentLookup s1 = newStudent("SVT002", "Trần Thị B");
        StudentLookup s2 = newStudent("SVT001", "Nguyễn Văn A");
        StudentLookup s3 = newStudent("SVT003", "Lê Văn C");
        enroll(mine, s1);
        enroll(mine, s2);
        enroll(another, s3);

        SectionStudentsResponse res = service.listStudents(lecturerA, mine.getId());

        assertEquals(2, res.students().size());
        assertEquals("SVT001", res.students().get(0).code()); // sắp theo mã
        assertEquals("SVT002", res.students().get(1).code());
    }

    @Test
    void xuatExcelDungLop() throws Exception {
        EcourseSection mine = newSection(lecturerA, "T-A5");
        enroll(mine, newStudent("SVT010", "Phạm Văn D"));
        enroll(mine, newStudent("SVT011", "Hoàng Thị E"));
        enroll(newSection(lecturerA, "T-A6"), newStudent("SVT099", "Không thuộc lớp"));

        ExportFile file = service.exportStudents(lecturerA, mine.getId());

        Set<String> values = new HashSet<>();
        DataFormatter fmt = new DataFormatter();
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(file.content()))) {
            for (Row row : wb.getSheetAt(0)) {
                for (Cell cell : row) {
                    values.add(fmt.formatCellValue(cell));
                }
            }
        }
        assertTrue(values.contains("SVT010"));
        assertTrue(values.contains("SVT011"));
        assertTrue(!values.contains("SVT099"));
        assertEquals("danh-sach-T-A5.xlsx", file.fileName());
    }
}