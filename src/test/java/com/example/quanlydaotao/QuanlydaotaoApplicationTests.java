package com.example.quanlydaotao;

import java.util.UUID;
import java.util.List;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.quanlydaotao.n6.controller.LookupController;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.ManagerStudentRequest;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.ManagerStudentResponse;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.ListStudentRequest;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.EquivalentCourseRequest;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.RegistrationPeriodRequest;
import com.example.quanlydaotao.n6.entity.EmployeeLookup;
import com.example.quanlydaotao.n6.entity.CourseLookup;
import com.example.quanlydaotao.n6.entity.EcourseSection;
import com.example.quanlydaotao.n6.entity.RegistrationPeriod;
import com.example.quanlydaotao.n6.entity.SemesterLookup;
import com.example.quanlydaotao.n6.entity.RoomLookup;
import com.example.quanlydaotao.n6.entity.SectionSchedule;
import com.example.quanlydaotao.n6.entity.StudentLookup;
import com.example.quanlydaotao.n6.repository.CourseLookupRepository;
import com.example.quanlydaotao.n6.repository.EcourseSectionRepository;
import com.example.quanlydaotao.n6.repository.EquivalentCourseRepository;
import com.example.quanlydaotao.n6.repository.EmployeeLookupRepository;
import com.example.quanlydaotao.n6.repository.ListStudentRepository;
import com.example.quanlydaotao.n6.repository.ManagerStudentRepository;
import com.example.quanlydaotao.n6.repository.RegistrationPeriodRepository;
import com.example.quanlydaotao.n6.repository.SemesterLookupRepository;
import com.example.quanlydaotao.n6.repository.RoomLookupRepository;
import com.example.quanlydaotao.n6.repository.SectionScheduleRepository;
import com.example.quanlydaotao.n6.repository.StudentLookupRepository;
import com.example.quanlydaotao.n6.service.EquivalentCourseService;
import com.example.quanlydaotao.n6.service.EcourseSectionService;
import com.example.quanlydaotao.n6.service.ListStudentService;
import com.example.quanlydaotao.n6.service.ManagerStudentService;
import com.example.quanlydaotao.n6.service.RegistrationPeriodService;
import org.springframework.web.server.ResponseStatusException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.example.quanlydaotao.n6.QuanlydaotaoApplication;

@SpringBootTest(classes = QuanlydaotaoApplication.class)
@ActiveProfiles("test")
class QuanlydaotaoApplicationTests {

	@Autowired
	private LookupController lookupController;

	@Autowired
	private StudentLookupRepository studentRepository;

	@Autowired
	private EmployeeLookupRepository employeeRepository;

	@Autowired
	private RoomLookupRepository roomRepository;

	@Autowired
	private SectionScheduleRepository scheduleRepository;

	@Autowired
	private SemesterLookupRepository semesterRepository;

	@Autowired
	private ManagerStudentRepository managerStudentRepository;

	@Autowired
	private ManagerStudentService managerStudentService;

	@Autowired
	private ListStudentRepository listStudentRepository;

	@Autowired
	private RegistrationPeriodRepository registrationPeriodRepository;

	@Autowired
	private ListStudentService listStudentService;

	@Autowired
	private CourseLookupRepository courseRepository;

	@Autowired
	private EcourseSectionRepository sectionRepository;

	@Autowired
	private EcourseSectionService sectionService;

	@Autowired
	private EquivalentCourseRepository equivalentCourseRepository;

	@Autowired
	private EquivalentCourseService equivalentCourseService;

	@Autowired
	private RegistrationPeriodService registrationPeriodService;

	@BeforeEach
	void setUp() {
		scheduleRepository.deleteAll();
		roomRepository.deleteAll();
		sectionRepository.deleteAll();
		managerStudentRepository.deleteAll();
		listStudentRepository.deleteAll();
		registrationPeriodRepository.deleteAll();
		equivalentCourseRepository.deleteAll();
		courseRepository.deleteAll();
		semesterRepository.deleteAll();
		studentRepository.deleteAll();
		employeeRepository.deleteAll();

		SemesterLookup semester = new SemesterLookup();
		semester.setId(UUID.fromString("932ba1e7-ca1b-4609-a015-f874f51c0c59"));
		semester.setCode("20261");
		semester.setName("Học kỳ 1 năm học 2026-2027");
		semester.setStartDate(java.time.LocalDate.of(2026, 8, 17));
		semester.setIsActive(true);
		semesterRepository.save(semester);

		StudentLookup student = new StudentLookup();
		student.setId(UUID.fromString("b6341d9e-f32c-5353-869c-4adfe2478e2d"));
		student.setCode("SV26_001");
		student.setFullName("Đậu Xuân Quang");
		studentRepository.save(student);

		EmployeeLookup lecturer = new EmployeeLookup();
		lecturer.setId(UUID.fromString("86f04d4e-40f2-4ed1-b861-7a13c6a9c002"));
		lecturer.setCode("GV001");
		lecturer.setFullName("Nguyễn Minh Giảng");
		employeeRepository.save(lecturer);
	}

	@Test
	void contextLoads() {
	}

	@Test
	void lookupsReturnStudentsAndLecturersAndAssignmentIsSaved() {
		assertEquals("20261", lookupController.semesters().get(0).code());
		assertEquals("Học kỳ 1 năm học 2026-2027", lookupController.semesters().get(0).name());
		assertEquals("SV26_001", lookupController.students().get(0).code());
		assertEquals("Đậu Xuân Quang", lookupController.students().get(0).fullName());
		assertEquals("GV001", lookupController.lecturers().get(0).code());
		assertEquals("Nguyễn Minh Giảng", lookupController.lecturers().get(0).fullName());

		ManagerStudentResponse saved = managerStudentService.assign(new ManagerStudentRequest(
				UUID.fromString("b6341d9e-f32c-5353-869c-4adfe2478e2d"),
				UUID.fromString("86f04d4e-40f2-4ed1-b861-7a13c6a9c002"),
				1,
				true,
				LocalDate.of(2026, 1, 1),
				LocalDate.of(2026, 6, 30)));
		assertEquals("SV26_001", saved.studentCode());
		assertEquals("GV001", saved.managerCode());
		assertEquals(true, saved.isPrimary());

		List<ManagerStudentResponse> assignments = managerStudentService.list();
		assertEquals(1, assignments.size());
		assertEquals("Đậu Xuân Quang", assignments.get(0).studentName());
		assertEquals("Nguyễn Minh Giảng", assignments.get(0).managerName());
	}

	@Test
	void managerAssignmentsRejectOverlappingDuplicatesAndAllowSeparatePeriods() {
		UUID studentId = UUID.fromString("b6341d9e-f32c-5353-869c-4adfe2478e2d");
		UUID managerId = UUID.fromString("86f04d4e-40f2-4ed1-b861-7a13c6a9c002");

		managerStudentService.assign(new ManagerStudentRequest(
				studentId, managerId, 2, false, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)));

		ResponseStatusException duplicate = assertThrows(ResponseStatusException.class, () ->
				managerStudentService.assign(new ManagerStudentRequest(
						studentId, managerId, 2, false, LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 28))));
		assertEquals(409, duplicate.getStatusCode().value());

		ManagerStudentResponse nextPeriod = managerStudentService.assign(new ManagerStudentRequest(
				studentId, managerId, 2, false, LocalDate.of(2026, 2, 1), null));
		assertEquals(LocalDate.of(2026, 2, 1), nextPeriod.validFrom());
		assertNull(nextPeriod.validUntil());
	}

	@Test
	void eligibleStudentCreditLimitCannotExceedRegistrationPeriodMaximum() {
		RegistrationPeriod period = new RegistrationPeriod();
		period.setName("Đợt test");
		period.setSemesterId(UUID.fromString("932ba1e7-ca1b-4609-a015-f874f51c0c59"));
		period.setStartTime(LocalDateTime.of(2026, 1, 1, 0, 0));
		period.setEndTime(LocalDateTime.of(2026, 2, 1, 0, 0));
		period.setMaxCredits(18);
		period.setMinCredits(0);
		period.setIsActive(true);
		period.setIsOpen(true);
		RegistrationPeriod savedPeriod = registrationPeriodRepository.save(period);

		ResponseStatusException tooManyCredits = assertThrows(ResponseStatusException.class, () ->
				listStudentService.add(savedPeriod.getId(), new ListStudentRequest(
						UUID.fromString("b6341d9e-f32c-5353-869c-4adfe2478e2d"), 19)));
		assertEquals(400, tooManyCredits.getStatusCode().value());

		var added = listStudentService.add(savedPeriod.getId(), new ListStudentRequest(
				UUID.fromString("b6341d9e-f32c-5353-869c-4adfe2478e2d"), 4));
		assertEquals(4, added.maxAllowedCredits());
	}

	@Test
	void equivalentRelationshipsRejectReverseDuplicatePairs() {
		UUID firstId = UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca001");
		UUID secondId = UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca002");
		saveCourse(firstId, "CS101");
		saveCourse(secondId, "CS102");

		equivalentCourseService.create(new EquivalentCourseRequest(firstId, secondId, 1, null, null));
		ResponseStatusException duplicate = assertThrows(ResponseStatusException.class, () ->
				equivalentCourseService.create(new EquivalentCourseRequest(secondId, firstId, 2, null, null)));
		assertEquals(409, duplicate.getStatusCode().value());
	}

	@Test
	void reverseOneWaySubstitutionsRemainDistinctRelationships() {
		UUID firstId = UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca001");
		UUID secondId = UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca002");
		saveCourse(firstId, "CS101");
		saveCourse(secondId, "CS102");

		equivalentCourseService.create(new EquivalentCourseRequest(firstId, secondId, 2, null, null));
		equivalentCourseService.create(new EquivalentCourseRequest(secondId, firstId, 2, null, null));
		assertEquals(2, equivalentCourseService.list().size());
	}

	@Test
	void registrationPeriodStatusReflectsDatesAndManualGate() {
		LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"));
		var notStarted = createPeriod(now.plusDays(2), now.plusDays(3), true);
		var open = createPeriod(now.minusDays(1), now.plusDays(1), true);
		var closed = createPeriod(now.minusDays(3), now.minusDays(2), true);
		var manuallyClosed = registrationPeriodService.toggle(open.id(), false);

		assertEquals("NOT_STARTED", notStarted.status());
		assertEquals("OPEN", open.status());
		assertEquals("CLOSED", closed.status());
		assertEquals("CLOSED", manuallyClosed.status());
	}

	@Test
	void scheduleSummariesGroupRepeatedMeetingsAndIncludeLecturerAndRoom() {
		UUID roomId = UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca004");
		RoomLookup room = new RoomLookup();
		room.setId(roomId);
		room.setRoomCode("A101");
		room.setRoomName("Phòng A101");
		roomRepository.save(room);

		UUID courseId = UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca007");
		saveCourse(courseId, "CS103");
		EcourseSection section = new EcourseSection();
		section.setCourseId(courseId);
		section.setSemesterId(UUID.fromString("932ba1e7-ca1b-4609-a015-f874f51c0c59"));
		section.setCode("CS103-01");
		section.setCourseCode("CS103");
		section.setCourseName("CS103");
		section.setCredits(3);
		section.setMaxCapacity(30);
		section.setCurrentEnrolled(0);
		section.setStatus(1);
		section = sectionRepository.save(section);

		SectionSchedule first = schedule(
				UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca005"),
				section.getId(),
				roomId,
				LocalDateTime.of(2026, 9, 1, 0, 0),
				LocalDateTime.of(2026, 9, 1, 0, 0));
		SectionSchedule second = schedule(
				UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca006"),
				section.getId(),
				roomId,
				LocalDateTime.of(2026, 9, 8, 0, 0),
				LocalDateTime.of(2026, 9, 8, 0, 0));
		scheduleRepository.saveAll(List.of(first, second));

		var response = sectionService.get(section.getId());
		assertEquals(1, response.schedules().size());
		assertEquals(1, response.schedules().get(0).dayOfWeek());
		assertEquals(2, response.schedules().get(0).startPeriod());
		assertEquals(4, response.schedules().get(0).endPeriod());
		assertEquals(2L, response.schedules().get(0).sessionCount());
		assertEquals("GV001", response.schedules().get(0).lecturerCode());
		assertEquals("Nguyễn Minh Giảng", response.schedules().get(0).lecturerName());
		assertEquals("A101", response.schedules().get(0).roomCode());
		assertEquals("Phòng A101", response.schedules().get(0).roomName());
		assertEquals(LocalDateTime.of(2026, 9, 1, 0, 0), response.schedules().get(0).firstDate());
		assertEquals(LocalDateTime.of(2026, 9, 8, 0, 0), response.schedules().get(0).lastDate());
	}

	private SectionSchedule schedule(
			UUID id,
			UUID sectionId,
			UUID roomId,
			LocalDateTime startDate,
			LocalDateTime endDate) {
		SectionSchedule schedule = new SectionSchedule();
		schedule.setId(id);
		schedule.setCourseSectionId(sectionId);
		schedule.setEmployeeId(UUID.fromString("86f04d4e-40f2-4ed1-b861-7a13c6a9c002"));
		schedule.setRoomId(roomId);
		schedule.setDayOfWeek(1);
		schedule.setStartPeriod(2);
		schedule.setEndPeriod(4);
		schedule.setStartDate(startDate);
		schedule.setEndDate(endDate);
		return schedule;
	}

	private com.example.quanlydaotao.n6.dto.RegistrationDtos.RegistrationPeriodResponse createPeriod(
			LocalDateTime start,
			LocalDateTime end,
			boolean isOpen) {
		return registrationPeriodService.create(new RegistrationPeriodRequest(
				"Đợt test " + start,
				UUID.fromString("932ba1e7-ca1b-4609-a015-f874f51c0c59"),
				start,
				end,
				0,
				18,
				true,
				isOpen));
	}

	private void saveCourse(UUID id, String code) {
		CourseLookup course = new CourseLookup();
		course.setId(id);
		course.setCode(code);
		course.setName(code);
		course.setCredits(java.math.BigDecimal.valueOf(3));
		course.setIsActive(true);
		courseRepository.save(course);
	}
}
