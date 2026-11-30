package com.example.quanlydaotao.n6.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.quanlydaotao.n6.dto.StudentPortalDtos.StudentGradeItem;
import com.example.quanlydaotao.n6.dto.StudentPortalDtos.StudentGradesResponse;
import com.example.quanlydaotao.n6.entity.CourseRegistration;
import com.example.quanlydaotao.n6.entity.EcourseSection;
import com.example.quanlydaotao.n6.entity.GradeScale;
import com.example.quanlydaotao.n6.entity.SectionGrade;
import com.example.quanlydaotao.n6.entity.SemesterLookup;
import com.example.quanlydaotao.n6.repository.CourseRegistrationRepository;
import com.example.quanlydaotao.n6.repository.SectionGradeRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Service
public class StudentGradeService {

    @PersistenceContext
    private EntityManager em;

    private final CourseRegistrationRepository registrationRepository;
    private final SectionGradeRepository gradeRepository;

    public StudentGradeService(
            CourseRegistrationRepository registrationRepository,
            SectionGradeRepository gradeRepository) {
        this.registrationRepository = registrationRepository;
        this.gradeRepository = gradeRepository;
    }

    @Transactional(readOnly = true)
    public StudentGradesResponse getGrades(UUID studentId, UUID semesterId) {
        List<CourseRegistration> registrations = registrationRepository.findActiveByStudent(studentId).stream()
                .filter(r -> r.getEcourseSectionId() != null)
                .toList();
        if (registrations.isEmpty()) {
            return new StudentGradesResponse(null, 0, 0, List.of());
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

        List<CourseRegistration> filteredRegs = registrations.stream()
                .filter(r -> {
                    EcourseSection s = sections.get(r.getEcourseSectionId());
                    return s != null && (semesterId == null || semesterId.equals(s.getSemesterId()));
                })
                .toList();
        if (filteredRegs.isEmpty()) {
            return new StudentGradesResponse(null, 0, 0, List.of());
        }

        Set<UUID> semesterIds = filteredRegs.stream()
                .map(r -> sections.get(r.getEcourseSectionId()).getSemesterId())
                .collect(Collectors.toSet());
        Map<UUID, String> semesterNames = new HashMap<>();
        em.createQuery("select m from SemesterLookup m where m.id in :ids", SemesterLookup.class)
                .setParameter("ids", semesterIds)
                .getResultList()
                .forEach(m -> semesterNames.put(m.getId(), m.getName()));

        List<UUID> regIds = filteredRegs.stream().map(CourseRegistration::getId).toList();
        Map<UUID, SectionGrade> gradesByReg = new HashMap<>();
        gradeRepository.findByCourseRegistrationIdIn(regIds)
                .forEach(g -> gradesByReg.put(g.getCourseRegistrationId(), g));

        List<GradeScale> scales = em.createQuery(
                "select g from GradeScale g where g.isActive = true order by g.minScore desc", GradeScale.class)
                .getResultList();

        List<StudentGradeItem> items = new ArrayList<>();
        BigDecimal weightedSum = BigDecimal.ZERO;
        int gradedCredits = 0;
        int totalCredits = 0;

        for (CourseRegistration r : filteredRegs) {
            EcourseSection s = sections.get(r.getEcourseSectionId());
            int credits = s.getCredits() == null ? 0 : s.getCredits();
            totalCredits += credits;

            SectionGrade grade = gradesByReg.get(r.getId());
            BigDecimal score = grade != null ? grade.getFinalScore() : null;
            String letterGrade = null;
            BigDecimal gpaValue = null;
            Boolean passed = null;
            String passStatus = null;

            if (score != null) {
                GradeScale matched = matchScale(scales, score);
                if (matched != null) {
                    letterGrade = matched.getLetterGrade();
                    gpaValue = matched.getGpaValue();
                    passed = matched.getIsPass();
                    passStatus = passed == null ? null : (Boolean.TRUE.equals(passed) ? "Đạt" : "Không đạt");
                    if (gpaValue != null && credits > 0) {
                        weightedSum = weightedSum.add(gpaValue.multiply(BigDecimal.valueOf(credits)));
                        gradedCredits += credits;
                    }
                }
            }

            items.add(new StudentGradeItem(
                    r.getId(),
                    s.getId(),
                    s.getCode(),
                    s.getCourseCode(),
                    s.getCourseName(),
                    s.getCredits(),
                    s.getSemesterId(),
                    semesterNames.get(s.getSemesterId()),
                    grade != null ? grade.getAttendanceScore() : null,
                    grade != null ? grade.getRegularScore() : null,
                    grade != null ? grade.getMidtermScore() : null,
                    grade != null ? grade.getExamScore() : null,
                    s.getAttendanceWeight() != null ? s.getAttendanceWeight() : 10,
                    s.getRegularWeight() != null ? s.getRegularWeight() : 20,
                    s.getMidtermWeight() != null ? s.getMidtermWeight() : 20,
                    s.getExamWeight() != null ? s.getExamWeight() : 50,
                    grade != null && grade.isLocked(),
                    score,
                    letterGrade,
                    gpaValue,
                    passed,
                    passStatus));
        }

        items.sort(Comparator.comparing(StudentGradeItem::sectionCode, Comparator.nullsLast(String::compareTo)));
        BigDecimal semesterGpa = gradedCredits > 0
                ? weightedSum.divide(BigDecimal.valueOf(gradedCredits), 2, RoundingMode.HALF_UP)
                : null;
        return new StudentGradesResponse(semesterGpa, gradedCredits, totalCredits, items);
    }

    private GradeScale matchScale(List<GradeScale> scales, BigDecimal score) {
        for (GradeScale g : scales) {
            if (g.getMinScore() != null && g.getMaxScore() != null
                    && score.compareTo(g.getMinScore()) >= 0
                    && score.compareTo(g.getMaxScore()) <= 0) {
                return g;
            }
        }
        return null;
    }
}
