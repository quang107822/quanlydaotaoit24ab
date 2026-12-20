package com.example.quanlydaotao.n6.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.dto.LecturerPortalDtos.ScheduleItem;
import com.example.quanlydaotao.n6.dto.StudentRegistrationDtos.OpenSectionItem;
import com.example.quanlydaotao.n6.dto.StudentRegistrationDtos.OpenSectionsResponse;
import com.example.quanlydaotao.n6.dto.StudentRegistrationDtos.PeriodInfo;
import com.example.quanlydaotao.n6.dto.StudentRegistrationDtos.RegistrationResult;
import com.example.quanlydaotao.n6.entity.CourseRegistration;
import com.example.quanlydaotao.n6.entity.EcourseSection;
import com.example.quanlydaotao.n6.entity.EmployeeLookup;
import com.example.quanlydaotao.n6.entity.ListStudent;
import com.example.quanlydaotao.n6.entity.RegistrationPeriod;
import com.example.quanlydaotao.n6.entity.SectionSchedule;
import com.example.quanlydaotao.n6.entity.SemesterLookup;
import com.example.quanlydaotao.n6.repository.CourseRegistrationRepository;
import com.example.quanlydaotao.n6.repository.EcourseSectionRepository;
import com.example.quanlydaotao.n6.repository.ListStudentRepository;
import com.example.quanlydaotao.n6.repository.RegistrationPeriodRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * Sinh viên tự đăng ký / hủy lớp học phần. studentId luôn lấy từ SESSION.
 * Mọi quy tắc kiểm tra ở server; client chỉ gửi mã lớp.
 */
@Service
public class StudentRegistrationService {

    private static final int REGISTRATION_ACTIVE = 1;
    private static final int REGISTRATION_CANCELLED = 2;   // GIẢ ĐỊNH: 2 = sinh viên tự hủy (3 = admin hủy lớp)
    private static final int REGISTRATION_TYPE_NEW = 1;    // 1 = Học mới
    private static final int SECTION_OPEN = 1;
    private static final int SECTION_FULL = 4;
    private static final int DEFAULT_MAX_CREDITS = 25;

    @PersistenceContext
    private EntityManager em;

    private final EcourseSectionRepository sectionRepository;
    private final CourseRegistrationRepository registrationRepository;
    private final ListStudentRepository listStudentRepository;
    private final RegistrationPeriodRepository periodRepository;

    public StudentRegistrationService(
            EcourseSectionRepository sectionRepository,
            CourseRegistrationRepository registrationRepository,
            ListStudentRepository listStudentRepository,
            RegistrationPeriodRepository periodRepository) {
        this.sectionRepository = sectionRepository;
        this.registrationRepository = registrationRepository;
        this.listStudentRepository = listStudentRepository;
        this.periodRepository = periodRepository;
    }

    // ------------------------------------------------------------------ danh sách lớp đang mở

    @Transactional(readOnly = true)
    public OpenSectionsResponse listOpenSections(UUID studentId, UUID semesterId, String keyword) {
        LocalDateTime now = LocalDateTime.now();
        List<CourseRegistration> myRegs = activeRegistrations(studentId);
        Map<UUID, EcourseSection> mySections = loadSections(
                myRegs.stream().map(CourseRegistration::getEcourseSectionId).collect(Collectors.toSet()));

        List<PeriodInfo> periods = new ArrayList<>();
        Map<UUID, RegistrationPeriod> periodBySemester = new HashMap<>();
        for (RegistrationPeriod p : openPeriods(now)) {
            Optional<ListStudent> eligible = eligibility(p.getId(), studentId);
            if (eligible.isEmpty()) {
                continue;
            }
            periods.add(new PeriodInfo(p.getId(), p.getName(), p.getStartTime(), p.getEndTime(),
                    creditLimit(p, eligible.get()), creditsInPeriod(myRegs, mySections, p.getId())));
            periodBySemester.putIfAbsent(p.getSemesterId(), p);
        }
        if (periodBySemester.isEmpty()) {
            return new OpenSectionsResponse(periods, List.of());
        }

        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        List<EcourseSection> sections = em.createQuery("""
                select s from EcourseSection s
                where s.deletedAt is null and s.status in (1, 4) and s.semesterId in :sems
                order by s.code
                """, EcourseSection.class)
                .setParameter("sems", periodBySemester.keySet())
                .getResultList()
                .stream()
                .filter(s -> semesterId == null || semesterId.equals(s.getSemesterId()))
                .filter(s -> kw.isEmpty() || contains(s.getCode(), kw)
                        || contains(s.getCourseCode(), kw) || contains(s.getCourseName(), kw))
                .toList();
        if (sections.isEmpty()) {
            return new OpenSectionsResponse(periods, List.of());
        }

        Set<UUID> sectionIds = sections.stream().map(EcourseSection::getId).collect(Collectors.toSet());
        Map<UUID, String> semesterNames = new HashMap<>();
        em.createQuery("select m from SemesterLookup m where m.id in :ids", SemesterLookup.class)
                .setParameter("ids", periodBySemester.keySet())
                .getResultList()
                .forEach(m -> semesterNames.put(m.getId(), m.getName()));

        Map<UUID, EmployeeLookup> lecturers = new HashMap<>();
        Set<UUID> lecturerIds = sections.stream().map(EcourseSection::getLecturerId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        if (!lecturerIds.isEmpty()) {
            em.createQuery("select e from EmployeeLookup e where e.id in :ids", EmployeeLookup.class)
                    .setParameter("ids", lecturerIds)
                    .getResultList()
                    .forEach(e -> lecturers.put(e.getId(), e));
        }

        Map<UUID, List<ScheduleItem>> scheduleItems = new HashMap<>();
        schedulesOf(sectionIds).forEach(c -> scheduleItems
                .computeIfAbsent(c.getCourseSectionId(), k -> new ArrayList<>()).add(toScheduleItem(c)));

        Map<UUID, CourseRegistration> regBySection = new HashMap<>();
        myRegs.forEach(r -> regBySection.putIfAbsent(r.getEcourseSectionId(), r));

        List<OpenSectionItem> items = new ArrayList<>();
        for (EcourseSection s : sections) {
            CourseRegistration reg = regBySection.get(s.getId());
            boolean registered = reg != null;
            int enrolled = s.getCurrentEnrolled() == null ? 0 : s.getCurrentEnrolled();
            int capacity = s.getMaxCapacity() == null ? 0 : s.getMaxCapacity();
            boolean full = enrolled >= capacity || Integer.valueOf(SECTION_FULL).equals(s.getStatus());
            EmployeeLookup lecturer = s.getLecturerId() == null ? null : lecturers.get(s.getLecturerId());
            items.add(new OpenSectionItem(
                    s.getId(), s.getCode(), s.getCourseCode(), s.getCourseName(), s.getCredits(),
                    s.getSemesterId(), semesterNames.get(s.getSemesterId()),
                    periodBySemester.get(s.getSemesterId()).getId(),
                    enrolled, capacity, full,
                    lecturer != null ? lecturer.getCode() : null,
                    lecturer != null ? lecturer.getFullName() : null,
                    scheduleItems.getOrDefault(s.getId(), List.of()),
                    registered, registered ? reg.getId() : null,
                    !registered && !full && Integer.valueOf(SECTION_OPEN).equals(s.getStatus())));
        }
        return new OpenSectionsResponse(periods, items);
    }

    // ------------------------------------------------------------------ đăng ký

    @Transactional
    public RegistrationResult register(UUID studentId, UUID sectionId) {
        // Khóa lớp đến hết giao dịch để 2 sinh viên không cùng lấy chỗ cuối
        EcourseSection section = sectionRepository.findActiveByIdForUpdate(sectionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy lớp học phần."));
        LocalDateTime now = LocalDateTime.now();

        RegistrationPeriod period = openPeriods(now).stream()
                .filter(p -> p.getSemesterId().equals(section.getSemesterId()))
                .findFirst()
                .orElseThrow(() -> conflict("Học kỳ của lớp này hiện không trong đợt đăng ký."));

        ListStudent eligible = eligibility(period.getId(), studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Bạn chưa được cấp quyền đăng ký trong đợt này."));

        int enrolled = section.getCurrentEnrolled() == null ? 0 : section.getCurrentEnrolled();
        int capacity = section.getMaxCapacity() == null ? 0 : section.getMaxCapacity();
        if (Integer.valueOf(SECTION_FULL).equals(section.getStatus()) || enrolled >= capacity) {
            throw conflict("Lớp đã đủ sĩ số.");
        }
        if (!Integer.valueOf(SECTION_OPEN).equals(section.getStatus())) {
            throw conflict("Lớp này hiện không mở đăng ký.");
        }

        List<CourseRegistration> mine = activeRegistrations(studentId).stream()
                .filter(r -> period.getId().equals(r.getRegistrationPeriodId()))
                .toList();
        Map<UUID, EcourseSection> mySections = loadSections(
                mine.stream().map(CourseRegistration::getEcourseSectionId).collect(Collectors.toSet()));

        for (CourseRegistration r : mine) {
            if (sectionId.equals(r.getEcourseSectionId())) {
                throw conflict("Bạn đã đăng ký lớp này rồi.");
            }
            EcourseSection other = mySections.get(r.getEcourseSectionId());
            if (other != null && other.getCourseId().equals(section.getCourseId())) {
                throw conflict("Bạn đã đăng ký môn này ở lớp " + other.getCode() + ".");
            }
        }

        int limit = creditLimit(period, eligible);
        int used = creditsInPeriod(mine, mySections, period.getId());
        int add = section.getCredits() == null ? 0 : section.getCredits();
        if (used + add > limit) {
            throw conflict("Vượt hạn mức tín chỉ: đã đăng ký " + used + ", lớp này " + add
                    + ", tối đa " + limit + ".");
        }

        checkScheduleConflict(section, mySections);

        // Dùng lại dòng đã hủy trước đó (nếu có) để không vi phạm ràng buộc duy nhất của DB
        CourseRegistration reg = em.createQuery("""
                select r from CourseRegistration r
                where r.studentId = :sid and r.ecourseSectionId = :sec
                  and r.registrationPeriodId = :pid and r.deletedAt is null and r.status <> 1
                """, CourseRegistration.class)
                .setParameter("sid", studentId)
                .setParameter("sec", sectionId)
                .setParameter("pid", period.getId())
                .setMaxResults(1)
                .getResultList()
                .stream().findFirst().orElseGet(CourseRegistration::new);
        reg.setStudentId(studentId);
        reg.setEcourseSectionId(sectionId);
        reg.setRegistrationPeriodId(period.getId());
        reg.setRegistrationType(REGISTRATION_TYPE_NEW);
        reg.setIsPaid(false);
        reg.setStatus(REGISTRATION_ACTIVE);
        reg.setRegisteredAt(now);
        reg = registrationRepository.save(reg);

        section.setCurrentEnrolled(enrolled + 1);
        if (enrolled + 1 >= capacity) {
            section.setStatus(SECTION_FULL);
        }
        sectionRepository.save(section);

        return new RegistrationResult(reg.getId(), sectionId, section.getCode(),
                used + add, limit, "Đăng ký thành công lớp " + section.getCode() + ".");
    }

    // ------------------------------------------------------------------ hủy

    @Transactional
    public RegistrationResult cancel(UUID studentId, UUID registrationId) {
        CourseRegistration reg = registrationRepository.findByIdAndDeletedAtIsNull(registrationId)
                .filter(r -> studentId.equals(r.getStudentId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đăng ký."));
        if (!Integer.valueOf(REGISTRATION_ACTIVE).equals(reg.getStatus())) {
            throw conflict("Đăng ký này đã được hủy trước đó.");
        }

        RegistrationPeriod period = reg.getRegistrationPeriodId() == null
                ? null
                : periodRepository.findByIdAndDeletedAtIsNull(reg.getRegistrationPeriodId()).orElse(null);
        if (!isWindowOpen(period, LocalDateTime.now())) {
            throw conflict("Đã hết thời gian đăng ký, không thể hủy.");
        }

        EcourseSection section = sectionRepository.findActiveByIdForUpdate(reg.getEcourseSectionId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy lớp học phần."));

        reg.setStatus(REGISTRATION_CANCELLED);
        registrationRepository.save(reg);

        int enrolled = Math.max(0, (section.getCurrentEnrolled() == null ? 0 : section.getCurrentEnrolled()) - 1);
        section.setCurrentEnrolled(enrolled);
        if (Integer.valueOf(SECTION_FULL).equals(section.getStatus())
                && enrolled < (section.getMaxCapacity() == null ? 0 : section.getMaxCapacity())) {
            section.setStatus(SECTION_OPEN);
        }
        sectionRepository.save(section);

        List<CourseRegistration> mine = activeRegistrations(studentId);
        Map<UUID, EcourseSection> mySections = loadSections(
                mine.stream().map(CourseRegistration::getEcourseSectionId).collect(Collectors.toSet()));
        int limit = eligibility(period.getId(), studentId)
                .map(ls -> creditLimit(period, ls)).orElse(creditLimit(period, null));
        return new RegistrationResult(reg.getId(), section.getId(), section.getCode(),
                creditsInPeriod(mine, mySections, period.getId()), limit,
                "Đã hủy đăng ký lớp " + section.getCode() + ".");
    }

    // ------------------------------------------------------------------ hàm hỗ trợ

    private List<RegistrationPeriod> openPeriods(LocalDateTime now) {
        return em.createQuery("""
                select p from RegistrationPeriod p
                where p.deletedAt is null and p.isActive = true and p.isOpen = true
                  and p.startTime <= :now and p.endTime >= :now
                """, RegistrationPeriod.class)
                .setParameter("now", now)
                .getResultList();
    }

    private boolean isWindowOpen(RegistrationPeriod p, LocalDateTime now) {
        return p != null && p.getDeletedAt() == null
                && Boolean.TRUE.equals(p.getIsActive()) && Boolean.TRUE.equals(p.getIsOpen())
                && !p.getStartTime().isAfter(now) && !p.getEndTime().isBefore(now);
    }

    private Optional<ListStudent> eligibility(UUID periodId, UUID studentId) {
        return listStudentRepository.findByRegistrationPeriodIdAndStudentIdAndDeletedAtIsNull(periodId, studentId)
                .filter(ls -> Boolean.TRUE.equals(ls.getIsActive()));
    }

    /** Hạn mức riêng của sinh viên; để trống thì dùng giới hạn chung của đợt. */
    private int creditLimit(RegistrationPeriod p, ListStudent ls) {
        if (ls != null && ls.getMaxAllowedCredits() != null) {
            return ls.getMaxAllowedCredits();
        }
        return p.getMaxCredits() != null ? p.getMaxCredits() : DEFAULT_MAX_CREDITS;
    }

    private List<CourseRegistration> activeRegistrations(UUID studentId) {
        return registrationRepository.findActiveByStudent(studentId).stream()
                .filter(r -> r.getEcourseSectionId() != null)
                .toList();
    }

    private Map<UUID, EcourseSection> loadSections(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return em.createQuery("select s from EcourseSection s where s.id in :ids and s.deletedAt is null",
                EcourseSection.class)
                .setParameter("ids", ids)
                .getResultList()
                .stream()
                .collect(Collectors.toMap(EcourseSection::getId, s -> s));
    }

    private int creditsInPeriod(List<CourseRegistration> regs, Map<UUID, EcourseSection> sections, UUID periodId) {
        int total = 0;
        for (CourseRegistration r : regs) {
            EcourseSection s = sections.get(r.getEcourseSectionId());
            if (s != null && periodId.equals(r.getRegistrationPeriodId()) && s.getCredits() != null) {
                total += s.getCredits();
            }
        }
        return total;
    }

    private List<SectionSchedule> schedulesOf(Collection<UUID> sectionIds) {
        if (sectionIds.isEmpty()) {
            return List.of();
        }
        return em.createQuery("""
                select c from SectionSchedule c
                where c.courseSectionId in :ids and c.deletedAt is null
                order by c.dayOfWeek, c.startPeriod
                """, SectionSchedule.class)
                .setParameter("ids", sectionIds)
                .getResultList();
    }

    private void checkScheduleConflict(EcourseSection target, Map<UUID, EcourseSection> mySections) {
        List<SectionSchedule> targetSchedules = schedulesOf(Set.of(target.getId()));
        if (targetSchedules.isEmpty()) {
            return;
        }
        for (SectionSchedule mine : schedulesOf(mySections.keySet())) {
            for (SectionSchedule t : targetSchedules) {
                if (overlaps(t, mine)) {
                    EcourseSection other = mySections.get(mine.getCourseSectionId());
                    throw conflict("Trùng lịch với lớp " + (other == null ? "đã đăng ký" : other.getCode()) + ".");
                }
            }
        }
    }

    private boolean overlaps(SectionSchedule a, SectionSchedule b) {
        if (a.getDayOfWeek() == null || !a.getDayOfWeek().equals(b.getDayOfWeek())) {
            return false;
        }
        if (a.getStartPeriod() == null || a.getEndPeriod() == null
                || b.getStartPeriod() == null || b.getEndPeriod() == null) {
            return false;
        }
        boolean periodsOverlap = a.getStartPeriod() <= b.getEndPeriod() && b.getStartPeriod() <= a.getEndPeriod();
        if (!periodsOverlap) {
            return false;
        }
        if (a.getStartDate() != null && a.getEndDate() != null && b.getStartDate() != null && b.getEndDate() != null) {
            return !a.getStartDate().isAfter(b.getEndDate()) && !b.getStartDate().isAfter(a.getEndDate());
        }
        return true;
    }

    private ScheduleItem toScheduleItem(SectionSchedule c) {
        // GIẢ ĐỊNH: 2..7 = Thứ 2..Thứ 7, 8 = Chủ nhật
        Integer d = c.getDayOfWeek();
        String day = d == null ? "" : (d >= 2 && d <= 7 ? "Thứ " + d : d == 8 ? "Chủ nhật" : "Ngày " + d);
        return new ScheduleItem(c.getDayOfWeek(), c.getStartPeriod(), c.getEndPeriod(),
                day + ", tiết " + c.getStartPeriod() + "-" + c.getEndPeriod());
    }

    private static boolean contains(String value, String lowerKeyword) {
        return value != null && value.toLowerCase().contains(lowerKeyword);
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}