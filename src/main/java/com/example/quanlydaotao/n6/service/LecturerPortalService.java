package com.example.quanlydaotao.n6.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.ExportFile;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.ScheduleItem;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.SectionItem;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.SectionStudentsResponse;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.StudentItem;
import com.example.quanlydaotao.n6.entity.CourseRegistration;
import com.example.quanlydaotao.n6.entity.EcourseSection;
import com.example.quanlydaotao.n6.entity.SectionSchedule;
import com.example.quanlydaotao.n6.entity.SemesterLookup;
import com.example.quanlydaotao.n6.entity.StudentLookup;
import com.example.quanlydaotao.n6.repository.CourseRegistrationRepository;
import com.example.quanlydaotao.n6.repository.EcourseSectionRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * Dữ liệu cho cổng giảng viên. Mọi hàm nhận lecturerId (= employees.id) từ SESSION,
 * không bao giờ từ client. Lớp không thuộc giảng viên thì trả 404.
 */
@Service
public class LecturerPortalService {

    private static final int REGISTRATION_ACTIVE = 1;

    @PersistenceContext
    private EntityManager em;

    private final EcourseSectionRepository sectionRepository;
    private final CourseRegistrationRepository registrationRepository;

    public LecturerPortalService(
            EcourseSectionRepository sectionRepository,
            CourseRegistrationRepository registrationRepository) {
        this.sectionRepository = sectionRepository;
        this.registrationRepository = registrationRepository;
    }

    @Transactional(readOnly = true)
    public List<SectionItem> listSections(UUID lecturerId, UUID semesterId) {
        String jpql = "select s from EcourseSection s where s.lecturerId = :lid and s.deletedAt is null"
                + (semesterId != null ? " and s.semesterId = :sem" : "")
                + " order by s.code";
        var query = em.createQuery(jpql, EcourseSection.class).setParameter("lid", lecturerId);
        if (semesterId != null) {
            query.setParameter("sem", semesterId);
        }
        List<EcourseSection> sections = query.getResultList();
        if (sections.isEmpty()) {
            return List.of();
        }

        Set<UUID> sectionIds = sections.stream().map(EcourseSection::getId).collect(Collectors.toSet());
        Set<UUID> semesterIds = sections.stream().map(EcourseSection::getSemesterId).collect(Collectors.toSet());

        Map<UUID, String> semesterNames = new HashMap<>();
        em.createQuery("select m from SemesterLookup m where m.id in :ids", SemesterLookup.class)
                .setParameter("ids", semesterIds)
                .getResultList()
                .forEach(m -> semesterNames.put(m.getId(), m.getName()));

        // GIẢ ĐỊNH: schedules.course_section_id = ecourse_sections.id (xem ghi chú cuối bài)
        Map<UUID, List<ScheduleItem>> schedules = new HashMap<>();
        em.createQuery("""
                select c from SectionSchedule c
                where c.courseSectionId in :ids and c.deletedAt is null
                order by c.dayOfWeek, c.startPeriod
                """, SectionSchedule.class)
                .setParameter("ids", sectionIds)
                .getResultList()
                .forEach(c -> schedules
                        .computeIfAbsent(c.getCourseSectionId(), k -> new ArrayList<>())
                        .add(toScheduleItem(c)));

        return sections.stream()
                .map(s -> new SectionItem(
                        s.getId(),
                        s.getCode(),
                        s.getCourseCode(),
                        s.getCourseName(),
                        s.getCredits(),
                        s.getSemesterId(),
                        semesterNames.get(s.getSemesterId()),
                        s.getCurrentEnrolled(),
                        s.getMaxCapacity(),
                        s.getStatus(),
                        schedules.getOrDefault(s.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public SectionStudentsResponse listStudents(UUID lecturerId, UUID sectionId) {
        EcourseSection section = requireOwnedSection(lecturerId, sectionId);

        List<CourseRegistration> registrations = registrationRepository
                .findByEcourseSectionIdAndStatusAndDeletedAtIsNullOrderByRegisteredAtDesc(
                        sectionId, REGISTRATION_ACTIVE);
        if (registrations.isEmpty()) {
            return new SectionStudentsResponse(section.getId(), section.getCode(), section.getCourseName(), List.of());
        }

        Set<UUID> studentIds = registrations.stream()
                .map(CourseRegistration::getStudentId)
                .collect(Collectors.toSet());

        List<StudentItem> students = em
                .createQuery("select st from StudentLookup st where st.id in :ids", StudentLookup.class)
                .setParameter("ids", studentIds)
                .getResultList()
                .stream()
                .map(st -> new StudentItem(st.getId(), st.getCode(), st.getFullName()))
                .sorted(Comparator.comparing(StudentItem::code, Comparator.nullsLast(String::compareTo)))
                .toList();

        return new SectionStudentsResponse(section.getId(), section.getCode(), section.getCourseName(), students);
    }

    @Transactional(readOnly = true)
    public ExportFile exportStudents(UUID lecturerId, UUID sectionId) {
        SectionStudentsResponse data = listStudents(lecturerId, sectionId);

        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Sinh viên");

            sheet.createRow(0).createCell(0)
                    .setCellValue("Lớp học phần: " + data.sectionCode() + " - " + data.courseName());

            Row header = sheet.createRow(2);
            header.createCell(0).setCellValue("STT");
            header.createCell(1).setCellValue("Mã sinh viên");
            header.createCell(2).setCellValue("Họ và tên");

            int rowIndex = 3;
            int stt = 1;
            for (StudentItem st : data.students()) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(stt++);
                row.createCell(1).setCellValue(st.code() == null ? "" : st.code());
                row.createCell(2).setCellValue(st.fullName() == null ? "" : st.fullName());
            }
            for (int i = 0; i < 3; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return new ExportFile("danh-sach-" + data.sectionCode() + ".xlsx", out.toByteArray());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể xuất file Excel.");
        }
    }

    /** Lớp phải tồn tại và thuộc đúng giảng viên, nếu không trả 404 (không tiết lộ lớp có tồn tại). */
    private EcourseSection requireOwnedSection(UUID lecturerId, UUID sectionId) {
        return sectionRepository.findByIdAndDeletedAtIsNull(sectionId)
                .filter(s -> lecturerId.equals(s.getLecturerId()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Không tìm thấy lớp học phần."));
    }

    private ScheduleItem toScheduleItem(SectionSchedule c) {
        // GIẢ ĐỊNH cách đánh số thứ: 2..7 = Thứ 2..Thứ 7, 8 = Chủ nhật (cần đối chiếu dữ liệu thật)
        Integer d = c.getDayOfWeek();
        String day = d == null ? "" : (d >= 2 && d <= 7 ? "Thứ " + d : d == 8 ? "Chủ nhật" : "Ngày " + d);
        String text = day + ", tiết " + c.getStartPeriod() + "-" + c.getEndPeriod();
        return new ScheduleItem(c.getDayOfWeek(), c.getStartPeriod(), c.getEndPeriod(), text);
    }
}