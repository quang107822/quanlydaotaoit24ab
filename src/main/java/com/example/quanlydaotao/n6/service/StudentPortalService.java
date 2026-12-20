package com.example.quanlydaotao.n6.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.ScheduleItem;
import com.example.quanlydaotao.n6.dto.StudentPortalDtos.EnrollmentItem;
import com.example.quanlydaotao.n6.dto.StudentPortalDtos.EnrollmentsResponse;
import com.example.quanlydaotao.n6.entity.CourseRegistration;
import com.example.quanlydaotao.n6.entity.EcourseSection;
import com.example.quanlydaotao.n6.entity.EmployeeLookup;
import com.example.quanlydaotao.n6.entity.SectionSchedule;
import com.example.quanlydaotao.n6.entity.SemesterLookup;
import com.example.quanlydaotao.n6.repository.CourseRegistrationRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * Dữ liệu cho cổng sinh viên. studentId luôn lấy từ SESSION, không nhận từ client.
 * Chỉ trả dữ liệu của chính sinh viên đó; không trả tên sinh viên khác.
 */
@Service
public class StudentPortalService {

    @PersistenceContext
    private EntityManager em;

    private final CourseRegistrationRepository registrationRepository;

    public StudentPortalService(CourseRegistrationRepository registrationRepository) {
        this.registrationRepository = registrationRepository;
    }

    @Transactional(readOnly = true)
    public EnrollmentsResponse listEnrollments(UUID studentId, UUID semesterId) {
        // Chỉ các ghi danh còn hiệu lực (status = 1, chưa xóa) của đúng sinh viên này
        List<CourseRegistration> registrations = registrationRepository.findActiveByStudent(studentId)
                .stream()
                .filter(r -> r.getEcourseSectionId() != null)
                .toList();
        if (registrations.isEmpty()) {
            return new EnrollmentsResponse(0, 0, 0, List.of());
        }

        Set<UUID> sectionIds = registrations.stream()
                .map(CourseRegistration::getEcourseSectionId)
                .collect(Collectors.toSet());

        Map<UUID, EcourseSection> sections = em
                .createQuery("select s from EcourseSection s where s.id in :ids and s.deletedAt is null",
                        EcourseSection.class)
                .setParameter("ids", sectionIds)
                .getResultList()
                .stream()
                .collect(Collectors.toMap(EcourseSection::getId, s -> s));
        if (sections.isEmpty()) {
            return new EnrollmentsResponse(0, 0, 0, List.of());
        }

        Set<UUID> semesterIds = sections.values().stream()
                .map(EcourseSection::getSemesterId).collect(Collectors.toSet());
        Map<UUID, String> semesterNames = new HashMap<>();
        em.createQuery("select m from SemesterLookup m where m.id in :ids", SemesterLookup.class)
                .setParameter("ids", semesterIds)
                .getResultList()
                .forEach(m -> semesterNames.put(m.getId(), m.getName()));

        Set<UUID> lecturerIds = sections.values().stream()
                .map(EcourseSection::getLecturerId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, EmployeeLookup> lecturers = new HashMap<>();
        if (!lecturerIds.isEmpty()) {
            em.createQuery("select e from EmployeeLookup e where e.id in :ids", EmployeeLookup.class)
                    .setParameter("ids", lecturerIds)
                    .getResultList()
                    .forEach(e -> lecturers.put(e.getId(), e));
        }

        // GIẢ ĐỊNH: schedules.course_section_id = ecourse_sections.id (giống cổng giảng viên)
        Map<UUID, List<ScheduleItem>> schedules = new HashMap<>();
        em.createQuery("""
                select c from SectionSchedule c
                where c.courseSectionId in :ids and c.deletedAt is null
                order by c.dayOfWeek, c.startPeriod
                """, SectionSchedule.class)
                .setParameter("ids", sections.keySet())
                .getResultList()
                .forEach(c -> schedules
                        .computeIfAbsent(c.getCourseSectionId(), k -> new ArrayList<>())
                        .add(toScheduleItem(c)));

        List<EnrollmentItem> items = new ArrayList<>();
        for (CourseRegistration r : registrations) {
            EcourseSection s = sections.get(r.getEcourseSectionId());
            if (s == null) {
                continue;
            }
            if (semesterId != null && !semesterId.equals(s.getSemesterId())) {
                continue;
            }
            EmployeeLookup lecturer = s.getLecturerId() == null ? null : lecturers.get(s.getLecturerId());
            boolean paid = Boolean.TRUE.equals(r.getIsPaid());
            items.add(new EnrollmentItem(
                    r.getId(),
                    s.getId(),
                    s.getCode(),
                    s.getCourseCode(),
                    s.getCourseName(),
                    s.getCredits(),
                    s.getSemesterId(),
                    semesterNames.get(s.getSemesterId()),
                    lecturer != null ? lecturer.getCode() : null,
                    lecturer != null ? lecturer.getFullName() : null,
                    schedules.getOrDefault(s.getId(), List.of()),
                    r.getRegisteredAt(),
                    r.getRegistrationType(),
                    typeLabel(r.getRegistrationType()),
                    paid,
                    paid ? "Đã nộp" : "Chưa nộp"));
        }
        items.sort(Comparator.comparing(EnrollmentItem::sectionCode, Comparator.nullsLast(String::compareTo)));

        int totalCredits = items.stream().mapToInt(i -> i.credits() == null ? 0 : i.credits()).sum();
        int paidCount = (int) items.stream().filter(EnrollmentItem::paid).count();
        return new EnrollmentsResponse(totalCredits, paidCount, items.size() - paidCount, items);
    }

    // GIẢ ĐỊNH: 1 (hoặc trống) = Học mới, giá trị khác = Học lại / cải thiện
    private String typeLabel(Integer type) {
        return (type == null || type == 1) ? "Học mới" : "Học lại / cải thiện";
    }

    private ScheduleItem toScheduleItem(SectionSchedule c) {
        // GIẢ ĐỊNH: 2..7 = Thứ 2..Thứ 7, 8 = Chủ nhật
        Integer d = c.getDayOfWeek();
        String day = d == null ? "" : (d >= 2 && d <= 7 ? "Thứ " + d : d == 8 ? "Chủ nhật" : "Ngày " + d);
        return new ScheduleItem(c.getDayOfWeek(), c.getStartPeriod(), c.getEndPeriod(),
                day + ", tiết " + c.getStartPeriod() + "-" + c.getEndPeriod());
    }
}