package com.example.quanlydaotao.n6.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.GradeItem;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.GradeSaveResult;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.GradeUpdateItem;
import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.SectionGradesResponse;
import com.example.quanlydaotao.n6.entity.CourseRegistration;
import com.example.quanlydaotao.n6.entity.EcourseSection;
import com.example.quanlydaotao.n6.entity.SectionGrade;
import com.example.quanlydaotao.n6.entity.StudentLookup;
import com.example.quanlydaotao.n6.repository.CourseRegistrationRepository;
import com.example.quanlydaotao.n6.repository.EcourseSectionRepository;
import com.example.quanlydaotao.n6.repository.SectionGradeRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Service
public class SectionGradeService {

    private static final int REGISTRATION_ACTIVE = 1;
    private static final int DEFAULT_ATTENDANCE_WEIGHT = 10;
    private static final int DEFAULT_REGULAR_WEIGHT = 20;
    private static final int DEFAULT_MIDTERM_WEIGHT = 20;
    private static final int DEFAULT_EXAM_WEIGHT = 50;

    @PersistenceContext
    private EntityManager em;

    private final EcourseSectionRepository sectionRepository;
    private final CourseRegistrationRepository registrationRepository;
    private final SectionGradeRepository gradeRepository;

    public SectionGradeService(
            EcourseSectionRepository sectionRepository,
            CourseRegistrationRepository registrationRepository,
            SectionGradeRepository gradeRepository) {
        this.sectionRepository = sectionRepository;
        this.registrationRepository = registrationRepository;
        this.gradeRepository = gradeRepository;
    }

    @Transactional(readOnly = true)
    public SectionGradesResponse listGrades(UUID lecturerId, UUID sectionId) {
        EcourseSection section = requireOwnedSection(lecturerId, sectionId);
        List<CourseRegistration> registrations = registrationRepository
                .findByEcourseSectionIdAndStatusAndDeletedAtIsNullOrderByRegisteredAtDesc(
                        sectionId, REGISTRATION_ACTIVE);
        int attW = weightOrDefault(section.getAttendanceWeight(), DEFAULT_ATTENDANCE_WEIGHT);
        int regW = weightOrDefault(section.getRegularWeight(), DEFAULT_REGULAR_WEIGHT);
        int midW = weightOrDefault(section.getMidtermWeight(), DEFAULT_MIDTERM_WEIGHT);
        int examW = weightOrDefault(section.getExamWeight(), DEFAULT_EXAM_WEIGHT);
        if (registrations.isEmpty()) {
            return new SectionGradesResponse(section.getId(), section.getCode(), section.getCourseName(),
                    attW, regW, midW, examW, List.of());
        }

        Set<UUID> studentIds = registrations.stream()
                .map(CourseRegistration::getStudentId)
                .collect(Collectors.toSet());
        Map<UUID, StudentLookup> students = new HashMap<>();
        em.createQuery("select st from StudentLookup st where st.id in :ids", StudentLookup.class)
                .setParameter("ids", studentIds)
                .getResultList()
                .forEach(st -> students.put(st.getId(), st));

        List<UUID> regIds = registrations.stream().map(CourseRegistration::getId).toList();
        Map<UUID, SectionGrade> gradesByReg = new HashMap<>();
        gradeRepository.findByCourseRegistrationIdIn(regIds)
                .forEach(g -> gradesByReg.put(g.getCourseRegistrationId(), g));

        List<GradeItem> items = registrations.stream()
                .map(r -> {
                    StudentLookup st = students.get(r.getStudentId());
                    SectionGrade g = gradesByReg.get(r.getId());
                    return new GradeItem(
                            r.getId(),
                            r.getStudentId(),
                            st != null ? st.getCode() : null,
                            st != null ? st.getFullName() : null,
                            g != null ? g.getAttendanceScore() : null,
                            g != null ? g.getRegularScore() : null,
                            g != null ? g.getMidtermScore() : null,
                            g != null ? g.getExamScore() : null,
                            g != null ? g.getFinalScore() : null,
                            g != null && g.isLocked());
                })
                .sorted(Comparator.comparing(GradeItem::studentCode, Comparator.nullsLast(String::compareTo)))
                .toList();

        return new SectionGradesResponse(section.getId(), section.getCode(), section.getCourseName(),
                attW, regW, midW, examW, items);
    }

    @Transactional
    public GradeSaveResult saveGrades(
            UUID lecturerId,
            UUID graderUserId,
            UUID sectionId,
            List<GradeUpdateItem> items) {
        EcourseSection section = requireOwnedSection(lecturerId, sectionId);
        if (items == null || items.isEmpty()) {
            return new GradeSaveResult(0, 0, 0, List.of(), "Không có dữ liệu điểm cần lưu.");
        }

        List<CourseRegistration> registrations = registrationRepository
                .findByEcourseSectionIdAndStatusAndDeletedAtIsNullOrderByRegisteredAtDesc(
                        sectionId, REGISTRATION_ACTIVE);
        Map<UUID, CourseRegistration> regById = registrations.stream()
                .collect(Collectors.toMap(CourseRegistration::getId, r -> r));

        for (GradeUpdateItem item : items) {
            if (item == null || item.registrationId() == null || !regById.containsKey(item.registrationId())) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Không tìm thấy đăng ký học phần trong lớp này.");
            }
            validateScore(item.attendance(), "Điểm chuyên cần");
            validateScore(item.regular(), "Điểm kiểm tra thường xuyên");
            validateScore(item.midterm(), "Điểm giữa học phần");
            validateScore(item.exam(), "Điểm thi");
        }

        Map<UUID, SectionGrade> existingByReg = new HashMap<>();
        if (!registrations.isEmpty()) {
            gradeRepository.findByCourseRegistrationIdIn(new ArrayList<>(regById.keySet()))
                    .forEach(g -> existingByReg.put(g.getCourseRegistrationId(), g));
        }

        int updated = 0;
        int deleted = 0;
        List<UUID> skippedLocked = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        for (GradeUpdateItem item : items) {
            SectionGrade existing = existingByReg.get(item.registrationId());
            if (existing != null && existing.isLocked()) {
                skippedLocked.add(item.registrationId());
                continue;
            }
            boolean allNull = item.attendance() == null && item.regular() == null
                    && item.midterm() == null && item.exam() == null;
            if (allNull) {
                if (existing != null) {
                    gradeRepository.delete(existing);
                    existingByReg.remove(item.registrationId());
                    deleted++;
                }
                continue;
            }
            SectionGrade grade = existing != null ? existing : new SectionGrade();
            grade.setCourseRegistrationId(item.registrationId());
            BigDecimal cc = scale2(item.attendance());
            BigDecimal kttx = scale2(item.regular());
            BigDecimal ghp = scale2(item.midterm());
            BigDecimal thi = scale2(item.exam());
            grade.setAttendanceScore(cc);
            grade.setRegularScore(kttx);
            grade.setMidtermScore(ghp);
            grade.setExamScore(thi);
            grade.setFinalScore(computeFinal(cc, kttx, ghp, thi, section));
            grade.setGradedBy(graderUserId);
            grade.setGradedAt(now);
            gradeRepository.save(grade);
            existingByReg.put(item.registrationId(), grade);
            updated++;
        }

        String msg = "Đã lưu " + updated + " điểm"
                + (deleted > 0 ? ", xóa " + deleted + " điểm" : "")
                + (skippedLocked.isEmpty() ? "." : ", bỏ qua " + skippedLocked.size() + " dòng đã khóa.");
        return new GradeSaveResult(updated, deleted, skippedLocked.size(), skippedLocked, msg);
    }

    @Transactional
    public int lockGrades(UUID lecturerId, UUID sectionId) {
        requireOwnedSection(lecturerId, sectionId);
        List<UUID> regIds = registrationRepository
                .findByEcourseSectionIdAndStatusAndDeletedAtIsNullOrderByRegisteredAtDesc(
                        sectionId, REGISTRATION_ACTIVE)
                .stream()
                .map(CourseRegistration::getId)
                .toList();
        if (regIds.isEmpty()) {
            return 0;
        }
        List<SectionGrade> toLock = gradeRepository.findByCourseRegistrationIdIn(regIds).stream()
                .filter(g -> !g.isLocked())
                .toList();
        toLock.forEach(g -> g.setLocked(true));
        gradeRepository.saveAll(toLock);
        return toLock.size();
    }

    @Transactional
    public void updateWeights(UUID lecturerId, UUID sectionId, int att, int reg, int mid, int exam) {
        EcourseSection section = requireOwnedSection(lecturerId, sectionId);
        if (att < 0 || reg < 0 || mid < 0 || exam < 0 || (att + reg + mid + exam) != 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Trọng số phải >= 0 và có tổng bằng 100%.");
        }
        List<UUID> regIds = registrationRepository
                .findByEcourseSectionIdAndStatusAndDeletedAtIsNullOrderByRegisteredAtDesc(
                        sectionId, REGISTRATION_ACTIVE)
                .stream()
                .map(CourseRegistration::getId)
                .toList();
        List<SectionGrade> grades = regIds.isEmpty()
                ? List.of()
                : gradeRepository.findByCourseRegistrationIdIn(regIds);
        if (!regIds.isEmpty() && grades.size() == regIds.size() && grades.stream().allMatch(SectionGrade::isLocked)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Toàn bộ điểm của lớp đã bị khóa, không thể thay đổi trọng số.");
        }

        section.setAttendanceWeight(att);
        section.setRegularWeight(reg);
        section.setMidtermWeight(mid);
        section.setExamWeight(exam);
        sectionRepository.save(section);

        List<SectionGrade> toRecalc = grades.stream()
                .filter(g -> !g.isLocked()
                        && g.getAttendanceScore() != null && g.getRegularScore() != null
                        && g.getMidtermScore() != null && g.getExamScore() != null)
                .toList();
        toRecalc.forEach(g -> g.setFinalScore(computeFinal(
                g.getAttendanceScore(), g.getRegularScore(), g.getMidtermScore(), g.getExamScore(), section)));
        if (!toRecalc.isEmpty()) {
            gradeRepository.saveAll(toRecalc);
        }
    }

    private static int weightOrDefault(Integer weight, int fallback) {
        return weight != null ? weight : fallback;
    }

    private static void validateScore(BigDecimal value, String label) {
        if (value != null && (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(BigDecimal.TEN) > 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    label + " phải nằm trong khoảng từ 0 đến 10.");
        }
    }

    private static BigDecimal scale2(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal computeFinal(
            BigDecimal cc, BigDecimal kttx, BigDecimal ghp, BigDecimal thi, EcourseSection section) {
        if (cc == null || kttx == null || ghp == null || thi == null) {
            return null;
        }
        BigDecimal hundred = BigDecimal.valueOf(100);
        BigDecimal wAtt = BigDecimal.valueOf(weightOrDefault(section.getAttendanceWeight(), DEFAULT_ATTENDANCE_WEIGHT))
                .divide(hundred);
        BigDecimal wReg = BigDecimal.valueOf(weightOrDefault(section.getRegularWeight(), DEFAULT_REGULAR_WEIGHT))
                .divide(hundred);
        BigDecimal wMid = BigDecimal.valueOf(weightOrDefault(section.getMidtermWeight(), DEFAULT_MIDTERM_WEIGHT))
                .divide(hundred);
        BigDecimal wExam = BigDecimal.valueOf(weightOrDefault(section.getExamWeight(), DEFAULT_EXAM_WEIGHT))
                .divide(hundred);
        return cc.multiply(wAtt)
                .add(kttx.multiply(wReg))
                .add(ghp.multiply(wMid))
                .add(thi.multiply(wExam))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private EcourseSection requireOwnedSection(UUID lecturerId, UUID sectionId) {
        return sectionRepository.findByIdAndDeletedAtIsNull(sectionId)
                .filter(s -> lecturerId.equals(s.getLecturerId()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Không tìm thấy lớp học phần."));
    }
}
