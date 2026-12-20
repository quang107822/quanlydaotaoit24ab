package com.example.quanlydaotao.n6.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.dto.RegistrationDtos.CourseRegistrationResponse;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.CourseRegistrationRequest;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.PaymentStatusRequest;
import com.example.quanlydaotao.n6.entity.CourseRegistration;
import com.example.quanlydaotao.n6.entity.EcourseSection;
import com.example.quanlydaotao.n6.entity.EquivalentCourse;
import com.example.quanlydaotao.n6.entity.ListStudent;
import com.example.quanlydaotao.n6.entity.RegistrationPeriod;
import com.example.quanlydaotao.n6.entity.StudentLookup;
import com.example.quanlydaotao.n6.repository.CourseHistoryRepository;
import com.example.quanlydaotao.n6.repository.CourseLookupRepository;
import com.example.quanlydaotao.n6.repository.CourseRegistrationRepository;
import com.example.quanlydaotao.n6.repository.EcourseSectionRepository;
import com.example.quanlydaotao.n6.repository.EquivalentCourseRepository;
import com.example.quanlydaotao.n6.repository.ListStudentRepository;
import com.example.quanlydaotao.n6.repository.RegistrationPeriodRepository;
import com.example.quanlydaotao.n6.repository.StudentLookupRepository;

@Service
public class CourseRegistrationQueryService {

    private static final ZoneId BUSINESS_TIME_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final CourseRegistrationRepository registrationRepository;
    private final EcourseSectionRepository sectionRepository;
    private final StudentLookupRepository studentRepository;
    private final RegistrationPeriodRepository periodRepository;
    private final ListStudentRepository listStudentRepository;
    private final CourseLookupRepository courseRepository;
    private final EquivalentCourseRepository equivalentCourseRepository;
    private final CourseHistoryRepository courseHistoryRepository;

    public CourseRegistrationQueryService(
            CourseRegistrationRepository registrationRepository,
            EcourseSectionRepository sectionRepository,
            StudentLookupRepository studentRepository,
            RegistrationPeriodRepository periodRepository,
            ListStudentRepository listStudentRepository,
            CourseLookupRepository courseRepository,
            EquivalentCourseRepository equivalentCourseRepository,
            CourseHistoryRepository courseHistoryRepository) {
        this.registrationRepository = registrationRepository;
        this.sectionRepository = sectionRepository;
        this.studentRepository = studentRepository;
        this.periodRepository = periodRepository;
        this.listStudentRepository = listStudentRepository;
        this.courseRepository = courseRepository;
        this.equivalentCourseRepository = equivalentCourseRepository;
        this.courseHistoryRepository = courseHistoryRepository;
    }

    @Transactional
    public CourseRegistrationResponse create(CourseRegistrationRequest request) {
        StudentLookup student = studentRepository.findByIdForUpdate(request.studentId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy sinh viên."));
        RegistrationPeriod period = periodRepository
                .findByIdAndDeletedAtIsNullForUpdate(request.registrationPeriodId())
                .filter(item -> Boolean.TRUE.equals(item.getIsActive()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đợt đăng ký."));
        requireOpenPeriod(period);

        EcourseSection section = sectionRepository.findActiveByIdForUpdate(request.ecourseSectionId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy lớp học phần."));
        if (!Integer.valueOf(1).equals(section.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Lớp học phần hiện không nhận đăng ký.");
        }
        if (!period.getSemesterId().equals(section.getSemesterId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Lớp học phần không thuộc học kỳ của đợt đăng ký.");
        }
        courseRepository.findActiveById(section.getCourseId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Môn học của lớp không còn hoạt động."));

        ListStudent eligibility = listStudentRepository
                .findByRegistrationPeriodIdAndStudentIdAndDeletedAtIsNull(
                        period.getId(),
                        student.getId())
                .filter(ListStudent::getIsActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Sinh viên chưa được cấp quyền trong đợt đăng ký này."));
        int registrationType = request.registrationType();
        if (registrationType != 1 && !Boolean.TRUE.equals(period.getAllowRetake())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Đợt đăng ký hiện không cho phép học lại hoặc cải thiện.");
        }

        List<EquivalentCourse> relations = activeEquivalences();
        List<CourseRegistration> currentRegistrations =
                registrationRepository.findActiveByStudent(student.getId());
        BigDecimal registeredCredits = BigDecimal.ZERO;
        for (CourseRegistration current : currentRegistrations) {
            RegisteredCourse registeredCourse = resolveRegisteredCourse(current);
            if (period.getSemesterId().equals(registeredCourse.semesterId())
                    && isDuplicateCourse(registeredCourse.courseId(), section.getCourseId(), relations)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Sinh viên đã đăng ký môn học này hoặc môn tương đương trong học kỳ.");
            }
            if (period.getId().equals(current.getRegistrationPeriodId())) {
                if (registeredCourse.credits() == null || registeredCourse.credits().signum() <= 0) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Không thể xác định số tín chỉ của một đăng ký hiện có.");
                }
                registeredCredits = registeredCredits.add(registeredCourse.credits());
            }
        }

        validatePrerequisites(student.getId(), section.getCourseId(), relations);
        validateRegistrationType(student.getId(), section.getCourseId(), registrationType, relations);
        validateCreditLimit(
                registeredCredits.add(BigDecimal.valueOf(section.getCredits())),
                period,
                eligibility);

        long occupiedSeats = Math.max(
                section.getCurrentEnrolled() == null ? 0 : section.getCurrentEnrolled(),
                registrationRepository.countByEcourseSectionIdAndStatusAndDeletedAtIsNull(section.getId(), 1));
        if (occupiedSeats >= section.getMaxCapacity()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Lớp học phần đã đủ sĩ số.");
        }

        CourseRegistration registration = new CourseRegistration();
        registration.setRegistrationPeriodId(period.getId());
        registration.setStudentId(student.getId());
        registration.setEcourseSectionId(section.getId());
        registration.setRegistrationType(registrationType);
        registration.setIsPaid(false);
        registration.setStatus(1);
        CourseRegistration saved = registrationRepository.save(registration);

        section.setCurrentEnrolled(Math.toIntExact(occupiedSeats + 1));
        sectionRepository.save(section);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CourseRegistrationResponse> listBySection(UUID sectionId) {
        if (!sectionRepository.existsById(sectionId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy lớp học phần.");
        }
        return registrationRepository
                .findByEcourseSectionIdAndStatusAndDeletedAtIsNullOrderByRegisteredAtDesc(sectionId, 1)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public void updatePayment(UUID id, PaymentStatusRequest request) {
        CourseRegistration registration = registrationRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đăng ký."));
        if (registration.getStatus() != 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Chỉ có thể cập nhật học phí cho đăng ký đang còn hiệu lực.");
        }
        registration.setIsPaid(request.isPaid());
        registrationRepository.save(registration);
    }

    private CourseRegistrationResponse toResponse(CourseRegistration registration) {
        StudentLookup student = studentRepository.findFirstById(registration.getStudentId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Đăng ký đang tham chiếu tới sinh viên không còn tồn tại."));
        EcourseSection section = registration.getEcourseSectionId() == null
                ? null
                : sectionRepository.findById(registration.getEcourseSectionId()).orElse(null);
        return new CourseRegistrationResponse(
                registration.getId(),
                registration.getRegistrationPeriodId(),
                student.getId(),
                student.getCode(),
                student.getFullName(),
                registration.getEcourseSectionId(),
                section == null ? null : section.getCode(),
                section == null ? null : section.getCourseCode(),
                section == null ? null : section.getCourseName(),
                registration.getRegistrationType(),
                registration.getReplacedGradeId(),
                registration.getIsPaid(),
                registration.getStatus(),
                registration.getRegisteredAt());
    }

    private void requireOpenPeriod(RegistrationPeriod period) {
        LocalDateTime now = LocalDateTime.now(BUSINESS_TIME_ZONE);
        if (!Boolean.TRUE.equals(period.getIsOpen())
                || now.isBefore(period.getStartTime())
                || now.isAfter(period.getEndTime())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Đợt đăng ký hiện chưa mở hoặc đã đóng.");
        }
    }

    private List<EquivalentCourse> activeEquivalences() {
        LocalDate today = LocalDate.now(BUSINESS_TIME_ZONE);
        return equivalentCourseRepository.findByIsActiveTrueAndDeletedAtIsNullOrderByCreatedAtDesc().stream()
                .filter(relation -> relation.getEffectDate() == null || !relation.getEffectDate().isAfter(today))
                .toList();
    }

    private void validatePrerequisites(
            UUID studentId,
            UUID courseId,
            List<EquivalentCourse> relations) {
        for (UUID prerequisiteId : courseHistoryRepository.findActivePrerequisites(courseId)) {
            boolean satisfied = prerequisiteCourseCandidates(prerequisiteId, relations).stream()
                    .flatMap(candidateId -> courseHistoryRepository
                            .findCompletedAttemptResults(studentId, candidateId)
                            .stream())
                    .anyMatch(Boolean::booleanValue);
            if (!satisfied) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Sinh viên chưa hoàn thành môn tiên quyết " + prerequisiteId + ".");
            }
        }
    }

    private void validateRegistrationType(
            UUID studentId,
            UUID courseId,
            int registrationType,
            List<EquivalentCourse> relations) {
        List<Boolean> previousResults = prerequisiteCourseCandidates(courseId, relations).stream()
                .flatMap(candidateId -> courseHistoryRepository
                        .findCompletedAttemptResults(studentId, candidateId)
                        .stream())
                .toList();
        boolean passedBefore = previousResults.stream().anyMatch(Boolean::booleanValue);
        boolean failedBefore = previousResults.stream().anyMatch(result -> !result);

        if (registrationType == 1 && (passedBefore || failedBefore)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Môn học đã có kết quả trước đó; hãy chọn học lại hoặc cải thiện.");
        }
        if (registrationType == 2 && (!failedBefore || passedBefore)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Chỉ được chọn học lại khi có kết quả không đạt và chưa có kết quả đạt.");
        }
        if (registrationType == 3 && !passedBefore) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Chỉ được chọn cải thiện khi sinh viên đã đạt môn học.");
        }
    }

    private Set<UUID> prerequisiteCourseCandidates(
            UUID courseId,
            List<EquivalentCourse> relations) {
        Set<UUID> candidates = new HashSet<>();
        candidates.add(courseId);
        for (EquivalentCourse relation : relations) {
            if (Integer.valueOf(1).equals(relation.getEquivalenceType())) {
                if (relation.getOriginalCourseId().equals(courseId)) {
                    candidates.add(relation.getEquivalentCourseId());
                } else if (relation.getEquivalentCourseId().equals(courseId)) {
                    candidates.add(relation.getOriginalCourseId());
                }
            } else if (relation.getEquivalentCourseId().equals(courseId)) {
                candidates.add(relation.getOriginalCourseId());
            }
        }
        return candidates;
    }

    private boolean isDuplicateCourse(
            UUID registeredCourseId,
            UUID requestedCourseId,
            List<EquivalentCourse> relations) {
        if (registeredCourseId.equals(requestedCourseId)) {
            return true;
        }
        return relations.stream().anyMatch(relation ->
                (Integer.valueOf(1).equals(relation.getEquivalenceType())
                        && ((relation.getOriginalCourseId().equals(registeredCourseId)
                                && relation.getEquivalentCourseId().equals(requestedCourseId))
                                || (relation.getEquivalentCourseId().equals(registeredCourseId)
                                        && relation.getOriginalCourseId().equals(requestedCourseId))))
                        || (Integer.valueOf(2).equals(relation.getEquivalenceType())
                                && relation.getOriginalCourseId().equals(registeredCourseId)
                                && relation.getEquivalentCourseId().equals(requestedCourseId)));
    }

    private RegisteredCourse resolveRegisteredCourse(CourseRegistration registration) {
        if (registration.getEcourseSectionId() != null) {
            EcourseSection section = sectionRepository.findById(registration.getEcourseSectionId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Đăng ký hiện có tham chiếu tới lớp không còn tồn tại."));
            return new RegisteredCourse(
                    section.getCourseId(),
                    section.getCredits() == null ? null : BigDecimal.valueOf(section.getCredits()),
                    section.getSemesterId());
        }
        if (registration.getCourseClassId() != null) {
            CourseHistoryRepository.CourseClass courseClass = courseHistoryRepository
                    .findCourseClass(registration.getCourseClassId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Đăng ký hiện có tham chiếu tới lớp cũ không thể xác định môn học."));
            return new RegisteredCourse(
                    courseClass.courseId(),
                    courseClass.credits(),
                    courseClass.semesterId());
        }
        throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Đăng ký hiện có không tham chiếu tới lớp học phần.");
    }

    private void validateCreditLimit(
            BigDecimal requestedTotal,
            RegistrationPeriod period,
            ListStudent eligibility) {
        Integer periodLimit = period.getMaxCredits();
        Integer studentLimit = eligibility.getMaxAllowedCredits();
        Integer effectiveLimit = studentLimit == null
                ? periodLimit
                : periodLimit == null ? studentLimit : Math.min(studentLimit, periodLimit);
        if (effectiveLimit != null && requestedTotal.compareTo(BigDecimal.valueOf(effectiveLimit)) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Tổng số tín chỉ vượt quá hạn mức của sinh viên hoặc đợt đăng ký.");
        }
    }

    private record RegisteredCourse(UUID courseId, BigDecimal credits, UUID semesterId) {
    }
}
