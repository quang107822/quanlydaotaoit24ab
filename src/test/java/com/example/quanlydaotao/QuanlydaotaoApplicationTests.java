package com.example.quanlydaotao;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.List;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.quanlydaotao.n6.controller.LookupController;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.ManagerStudentRequest;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.ManagerStudentResponse;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.ListStudentRequest;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.EquivalentCourseRequest;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.CourseRegistrationRequest;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.RegistrationPeriodRequest;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.CourseRegistrationResponse;
import com.example.quanlydaotao.n6.entity.CourseRegistration;
import com.example.quanlydaotao.n6.entity.EmployeeLookup;
import com.example.quanlydaotao.n6.entity.CourseLookup;
import com.example.quanlydaotao.n6.entity.EcourseSection;
import com.example.quanlydaotao.n6.entity.ListStudent;
import com.example.quanlydaotao.n6.entity.ManagerStudent;
import com.example.quanlydaotao.n6.entity.RegistrationPeriod;
import com.example.quanlydaotao.n6.entity.SemesterLookup;
import com.example.quanlydaotao.n6.entity.RoomLookup;
import com.example.quanlydaotao.n6.entity.SectionSchedule;
import com.example.quanlydaotao.n6.entity.StudentLookup;
import com.example.quanlydaotao.n6.repository.CourseLookupRepository;
import com.example.quanlydaotao.n6.repository.CourseRegistrationRepository;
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
import com.example.quanlydaotao.n6.service.CourseRegistrationQueryService;
import com.example.quanlydaotao.n6.service.ListStudentService;
import com.example.quanlydaotao.n6.service.ManagerStudentService;
import com.example.quanlydaotao.n6.service.RegistrationPeriodService;
import org.springframework.web.server.ResponseStatusException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.example.quanlydaotao.n6.QuanlydaotaoApplication;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(classes = QuanlydaotaoApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc
class QuanlydaotaoApplicationTests {

	@Autowired
	private MockMvc mockMvc;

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
	private CourseRegistrationRepository courseRegistrationRepository;

	@Autowired
	private CourseRegistrationQueryService courseRegistrationService;

	@Autowired
	private JdbcTemplate jdbcTemplate;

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
		prepareCourseHistoryTables();
		courseRegistrationRepository.deleteAll();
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
	void courseCatalogCreatesNewCoursesAndRejectsDuplicateCodes() throws Exception {
		String request = """
				{"code":"NEW101","name":"Môn học mới","credits":3}
				""";

		mockMvc.perform(post("/api/v1/courses")
				.with(SecurityMockMvcRequestPostProcessors.user("admin").roles("ADMIN"))
				.contentType(MediaType.APPLICATION_JSON)
				.content(request))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.code").value("NEW101"))
				.andExpect(jsonPath("$.name").value("Môn học mới"))
				.andExpect(jsonPath("$.credits").value(3));

		mockMvc.perform(post("/api/v1/courses")
				.with(SecurityMockMvcRequestPostProcessors.user("admin").roles("ADMIN"))
				.contentType(MediaType.APPLICATION_JSON)
				.content(request))
				.andExpect(status().isConflict());
	}

	@Test
	void sectionCanAssignALecturer() throws Exception {
		CourseLookup course = saveCourse(UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca021"), "CS301");
		EcourseSection section = saveSection(course, "CS301-01", 3, 30);
		UUID lecturerId = UUID.fromString("86f04d4e-40f2-4ed1-b861-7a13c6a9c002");

		mockMvc.perform(patch("/api/v1/ecourse-sections/{id}/lecturer", section.getId())
				.with(SecurityMockMvcRequestPostProcessors.user("admin").roles("ADMIN"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"lecturerId":"%s"}
						""".formatted(lecturerId)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.lecturerId").value(lecturerId.toString()))
				.andExpect(jsonPath("$.lecturerCode").value("GV001"))
				.andExpect(jsonPath("$.lecturerName").value("Nguyễn Minh Giảng"));
	}

	@Test
	void lookupsReturnStudentsAndLecturersAndAssignmentIsSaved() {
		assertEquals("20261", lookupController.semesters().get(0).code());
		assertEquals("Học kỳ 1 năm học 2026-2027", lookupController.semesters().get(0).name());
		assertEquals("SV26_001", lookupController.students().get(0).code());
		assertEquals("Đậu Xuân Quang", lookupController.students().get(0).fullName());
		assertEquals("GV001", lookupController.lecturers().get(0).code());
		assertEquals("Nguyễn Minh Giảng", lookupController.lecturers().get(0).fullName());
		LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

		ManagerStudentResponse saved = managerStudentService.assign(new ManagerStudentRequest(
				UUID.fromString("b6341d9e-f32c-5353-869c-4adfe2478e2d"),
				UUID.fromString("86f04d4e-40f2-4ed1-b861-7a13c6a9c002"),
				1,
				true,
				today,
				today.plusMonths(6)));
		assertEquals("SV26_001", saved.studentCode());
		assertEquals("GV001", saved.managerCode());
		assertEquals(true, saved.isPrimary());
		assertEquals(today, saved.validFrom());

		List<ManagerStudentResponse> assignments = managerStudentService.list();
		assertEquals(1, assignments.size());
		assertEquals("Đậu Xuân Quang", assignments.get(0).studentName());
		assertEquals("Nguyễn Minh Giảng", assignments.get(0).managerName());
		assertEquals(today, assignments.get(0).validFrom());
	}

	@Test
	void managerAssignmentsRejectOverlappingDuplicates() {
		UUID studentId = UUID.fromString("b6341d9e-f32c-5353-869c-4adfe2478e2d");
		UUID managerId = UUID.fromString("86f04d4e-40f2-4ed1-b861-7a13c6a9c002");
		LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

		managerStudentService.assign(new ManagerStudentRequest(
				studentId, managerId, 2, false, today, today.plusDays(10)));

		ResponseStatusException duplicate = assertThrows(ResponseStatusException.class, () ->
				managerStudentService.assign(new ManagerStudentRequest(
						studentId, managerId, 2, false, today, today.plusDays(20))));
		assertEquals(409, duplicate.getStatusCode().value());
	}

	@Test
	void managerAssignmentStartsOnCreationDateAndCanFollowExpiredAssignment() {
		UUID studentId = UUID.fromString("b6341d9e-f32c-5353-869c-4adfe2478e2d");
		UUID managerId = UUID.fromString("86f04d4e-40f2-4ed1-b861-7a13c6a9c002");
		LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

		ManagerStudent expiredAssignment = new ManagerStudent();
		expiredAssignment.setStudentId(studentId);
		expiredAssignment.setManagerId(managerId);
		expiredAssignment.setRoleType(2);
		expiredAssignment.setIsPrimary(false);
		expiredAssignment.setCreatedAt(today.minusDays(10).atStartOfDay());
		expiredAssignment.setValidUntil(today.minusDays(1));
		managerStudentRepository.save(expiredAssignment);

		ManagerStudentResponse nextPeriod = managerStudentService.assign(new ManagerStudentRequest(
				studentId, managerId, 2, false, today, null));
		assertEquals(today, nextPeriod.validFrom());
		assertNull(nextPeriod.validUntil());
	}

	@Test
	void managerAssignmentCannotStartInTheFutureWithoutSchemaSupport() {
		LocalDate tomorrow = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1);
		ResponseStatusException futureStart = assertThrows(ResponseStatusException.class, () ->
				managerStudentService.assign(new ManagerStudentRequest(
						UUID.fromString("b6341d9e-f32c-5353-869c-4adfe2478e2d"),
						UUID.fromString("86f04d4e-40f2-4ed1-b861-7a13c6a9c002"),
						2,
						false,
						tomorrow,
						null)));
		assertEquals(400, futureStart.getStatusCode().value());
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
		assertEquals(1, listStudentService.list(savedPeriod.getId()).size());

		ResponseStatusException duplicate = assertThrows(ResponseStatusException.class, () ->
				listStudentService.add(savedPeriod.getId(), new ListStudentRequest(
						UUID.fromString("b6341d9e-f32c-5353-869c-4adfe2478e2d"), 4)));
		assertEquals(409, duplicate.getStatusCode().value());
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
	void registrationPeriodApiRejectsMinimumCreditsAboveMaximumWithUsefulError() throws Exception {
		LocalDateTime start = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(2);
		String request = registrationPeriodJson("Đợt tín chỉ sai", start, start.plusDays(1), 12, 5);

		mockMvc.perform(post("/api/v1/registration-periods")
				.with(SecurityMockMvcRequestPostProcessors.user("admin").roles("ADMIN"))
				.contentType(MediaType.APPLICATION_JSON)
				.content(request))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("Giới hạn tín chỉ không hợp lệ."));
		assertEquals(0, registrationPeriodRepository.count());
	}

	@Test
	void registrationPeriodApiCreatesValidCreditRangeAndRejectsOverlaps() throws Exception {
		LocalDateTime start = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(2);
		String validRequest = registrationPeriodJson("Đợt tín chỉ hợp lệ", start, start.plusDays(1), 0, 5);

		mockMvc.perform(post("/api/v1/registration-periods")
				.with(SecurityMockMvcRequestPostProcessors.user("admin").roles("ADMIN"))
				.contentType(MediaType.APPLICATION_JSON)
				.content(validRequest))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.maxCredits").value(5));

		String overlappingRequest = registrationPeriodJson(
				"Đợt bị trùng",
				start.plusHours(1),
				start.plusDays(1).plusHours(1),
				0,
				5);
		mockMvc.perform(post("/api/v1/registration-periods")
				.with(SecurityMockMvcRequestPostProcessors.user("admin").roles("ADMIN"))
				.contentType(MediaType.APPLICATION_JSON)
				.content(overlappingRequest))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value(
						"Thời gian đăng ký bị chồng lấp với một đợt khác trong cùng học kỳ."));
		assertEquals(1, registrationPeriodRepository.count());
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

	@Test
	void courseRegistrationRequiresOpenPeriodEligibilityAndMatchingSemester() {
		UUID courseId = UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca010");
		CourseLookup course = saveCourse(courseId, "CS201");
		RegistrationPeriod period = openPeriod(12);
		EcourseSection section = saveSection(course, "CS201-01", 3, 10);

		ResponseStatusException notEligible = assertThrows(ResponseStatusException.class, () ->
				courseRegistrationService.create(registrationRequest(period, section, 1)));
		assertEquals(403, notEligible.getStatusCode().value());

		grantEligibility(period, 12);
		EcourseSection wrongSemesterSection = sectionRepository.findById(section.getId()).orElseThrow();
		wrongSemesterSection.setSemesterId(UUID.fromString("932ba1e7-ca1b-4609-a015-f874f51c0c60"));
		wrongSemesterSection = sectionRepository.save(wrongSemesterSection);
		EcourseSection mismatchedSection = wrongSemesterSection;
		ResponseStatusException wrongSemester = assertThrows(ResponseStatusException.class, () ->
				courseRegistrationService.create(registrationRequest(period, mismatchedSection, 1)));
		assertEquals(400, wrongSemester.getStatusCode().value());

		period.setIsOpen(false);
		registrationPeriodRepository.save(period);
		EcourseSection openSemesterSection = sectionRepository.findById(section.getId()).orElseThrow();
		openSemesterSection.setSemesterId(period.getSemesterId());
		openSemesterSection = sectionRepository.save(openSemesterSection);
		EcourseSection closedPeriodSection = openSemesterSection;
		ResponseStatusException closed = assertThrows(ResponseStatusException.class, () ->
				courseRegistrationService.create(registrationRequest(period, closedPeriodSection, 1)));
		assertEquals(409, closed.getStatusCode().value());
	}

	@Test
	void courseRegistrationEnforcesCreditLimitCapacityAndDuplicateCourse() {
		UUID courseId = UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca011");
		CourseLookup course = saveCourse(courseId, "CS202");
		RegistrationPeriod period = openPeriod(12);
		grantEligibility(period, 3);
		EcourseSection firstSection = saveSection(course, "CS202-01", 3, 2);

		CourseRegistrationResponse created = courseRegistrationService.create(
				registrationRequest(period, firstSection, 1));
		assertEquals(1, created.status());
		assertEquals(1, sectionRepository.findById(firstSection.getId()).orElseThrow().getCurrentEnrolled());
		CourseRegistration persisted = courseRegistrationRepository.findById(created.id()).orElseThrow();
		assertNull(persisted.getCourseClassId());
		assertEquals(firstSection.getId(), persisted.getEcourseSectionId());

		EcourseSection secondSection = saveSection(course, "CS202-02", 1, 2);
		ResponseStatusException duplicate = assertThrows(ResponseStatusException.class, () ->
				courseRegistrationService.create(registrationRequest(period, secondSection, 1)));
		assertEquals(409, duplicate.getStatusCode().value());
		assertEquals(1, courseRegistrationRepository.countByRegistrationPeriodIdAndDeletedAtIsNull(period.getId()));

		UUID otherCourseId = UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca012");
		CourseLookup otherCourse = saveCourse(otherCourseId, "CS203");
		EcourseSection overLimitSection = saveSection(otherCourse, "CS203-01", 1, 2);
		ListStudent eligibility = listStudentRepository
				.findByRegistrationPeriodIdAndStudentIdAndDeletedAtIsNull(
						period.getId(),
						UUID.fromString("b6341d9e-f32c-5353-869c-4adfe2478e2d"))
				.orElseThrow();
		eligibility.setMaxAllowedCredits(3);
		listStudentRepository.save(eligibility);

		ResponseStatusException creditLimit = assertThrows(ResponseStatusException.class, () ->
				courseRegistrationService.create(registrationRequest(period, overLimitSection, 1)));
		assertEquals(409, creditLimit.getStatusCode().value());
	}

	@Test
	void courseRegistrationRejectsPrerequisitesAndInvalidRetakeRequests() {
		UUID courseId = UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca013");
		UUID prerequisiteId = UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca014");
		CourseLookup course = saveCourse(courseId, "CS204");
		saveCourse(prerequisiteId, "CS203");
		RegistrationPeriod period = openPeriod(12);
		period.setAllowRetake(true);
		registrationPeriodRepository.save(period);
		grantEligibility(period, 12);
		EcourseSection section = saveSection(course, "CS204-01", 3, 10);
		jdbcTemplate.update(
				"INSERT INTO course_prerequisites (id, course_id, prerequisite_course_id, is_active) VALUES (?, ?, ?, TRUE)",
				UUID.randomUUID(),
				courseId,
				prerequisiteId);

		ResponseStatusException missingPrerequisite = assertThrows(ResponseStatusException.class, () ->
				courseRegistrationService.create(registrationRequest(period, section, 1)));
		assertEquals(409, missingPrerequisite.getStatusCode().value());

		jdbcTemplate.update("DELETE FROM course_prerequisites");
		ResponseStatusException noFailedAttempt = assertThrows(ResponseStatusException.class, () ->
				courseRegistrationService.create(registrationRequest(period, section, 2)));
		assertEquals(409, noFailedAttempt.getStatusCode().value());
	}

	@Test
	void courseRegistrationAllowsRetakeAfterRecordedFailingGrade() {
		UUID courseId = UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca015");
		CourseLookup course = saveCourse(courseId, "CS205");
		RegistrationPeriod period = openPeriod(12);
		grantEligibility(period, 12);
		EcourseSection section = saveSection(course, "CS205-01", 3, 10);
		addHistoricalAttempt(courseId, BigDecimal.valueOf(4.5));

		CourseRegistrationResponse saved = courseRegistrationService.create(
				registrationRequest(period, section, 2));
		assertEquals(2, saved.registrationType());
	}

	@Test
	void courseRegistrationAllowsImprovementAfterRecordedPassingGrade() {
		UUID courseId = UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca016");
		CourseLookup course = saveCourse(courseId, "CS206");
		RegistrationPeriod period = openPeriod(12);
		grantEligibility(period, 12);
		EcourseSection section = saveSection(course, "CS206-01", 3, 10);
		addHistoricalAttempt(courseId, BigDecimal.valueOf(8));

		CourseRegistrationResponse saved = courseRegistrationService.create(
				registrationRequest(period, section, 3));
		assertEquals(3, saved.registrationType());
	}

	@Test
	void courseRegistrationRejectsDuplicateCourseAcrossPeriodsInSameSemester() {
		UUID courseId = UUID.fromString("f2b1f26e-33ef-4e31-b35e-0b150c4ca017");
		CourseLookup course = saveCourse(courseId, "CS207");
		RegistrationPeriod period = openPeriod(12);
		grantEligibility(period, 12);
		EcourseSection section = saveSection(course, "CS207-01", 3, 10);
		addHistoricalAttempt(courseId, BigDecimal.valueOf(4.5), period.getSemesterId());

		ResponseStatusException duplicate = assertThrows(ResponseStatusException.class, () ->
				courseRegistrationService.create(registrationRequest(period, section, 2)));
		assertEquals(409, duplicate.getStatusCode().value());
	}

	private void prepareCourseHistoryTables() {
		jdbcTemplate.execute("""
				CREATE TABLE IF NOT EXISTS course_prerequisites (
					id UUID PRIMARY KEY,
					course_id UUID NOT NULL,
					prerequisite_course_id UUID NOT NULL,
					is_active BOOLEAN NOT NULL,
					deleted_at TIMESTAMP
				)
				""");
		jdbcTemplate.execute("""
				CREATE TABLE IF NOT EXISTS courses_classes (
					id UUID PRIMARY KEY,
					course_id UUID NOT NULL,
					semester_id UUID NOT NULL
				)
				""");
		jdbcTemplate.execute("""
				CREATE TABLE IF NOT EXISTS grade_components (
					id UUID PRIMARY KEY,
					course_class_id UUID NOT NULL,
					weight_percentage DECIMAL(5, 2) NOT NULL,
					is_required SMALLINT NOT NULL,
					is_active BOOLEAN NOT NULL,
					deleted_at TIMESTAMP
				)
				""");
		jdbcTemplate.execute("""
				CREATE TABLE IF NOT EXISTS student_component_grades (
					id UUID PRIMARY KEY,
					registration_id UUID NOT NULL,
					component_id UUID NOT NULL,
					score DECIMAL(4, 2),
					is_active BOOLEAN NOT NULL,
					deleted_at TIMESTAMP
				)
				""");
		jdbcTemplate.execute("""
				CREATE TABLE IF NOT EXISTS grade_scales (
					id UUID PRIMARY KEY,
					min_score DECIMAL(4, 2) NOT NULL,
					max_score DECIMAL(4, 2) NOT NULL,
					is_pass BOOLEAN NOT NULL,
					is_active BOOLEAN NOT NULL,
					deleted_at TIMESTAMP
				)
				""");
		jdbcTemplate.update("DELETE FROM course_prerequisites");
		jdbcTemplate.update("DELETE FROM student_component_grades");
		jdbcTemplate.update("DELETE FROM grade_components");
		jdbcTemplate.update("DELETE FROM grade_scales");
		jdbcTemplate.update("DELETE FROM courses_classes");
	}

	private RegistrationPeriod openPeriod(int maxCredits) {
		LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"));
		RegistrationPeriod period = new RegistrationPeriod();
		period.setName("Đợt ghi danh test");
		period.setSemesterId(UUID.fromString("932ba1e7-ca1b-4609-a015-f874f51c0c59"));
		period.setStartTime(now.minusHours(1));
		period.setEndTime(now.plusHours(1));
		period.setMinCredits(0);
		period.setMaxCredits(maxCredits);
		period.setAllowRetake(true);
		period.setIsOpen(true);
		period.setIsActive(true);
		return registrationPeriodRepository.save(period);
	}

	private ListStudent grantEligibility(RegistrationPeriod period, int maxCredits) {
		return listStudentRepository.save(eligibilityRepository(period, maxCredits));
	}

	private ListStudent eligibilityRepository(RegistrationPeriod period, int maxCredits) {
		ListStudent eligibility = new ListStudent();
		eligibility.setRegistrationPeriodId(period.getId());
		eligibility.setStudentId(UUID.fromString("b6341d9e-f32c-5353-869c-4adfe2478e2d"));
		eligibility.setMaxAllowedCredits(maxCredits);
		eligibility.setIsActive(true);
		return eligibility;
	}

	private EcourseSection saveSection(CourseLookup course, String code, int credits, int maxCapacity) {
		EcourseSection section = new EcourseSection();
		section.setCourseId(course.getId());
		section.setSemesterId(UUID.fromString("932ba1e7-ca1b-4609-a015-f874f51c0c59"));
		section.setCode(code);
		section.setCourseCode(course.getCode());
		section.setCourseName(course.getName());
		section.setCredits(credits);
		section.setMaxCapacity(maxCapacity);
		section.setCurrentEnrolled(0);
		section.setStatus(1);
		return sectionRepository.save(section);
	}

	private CourseRegistrationRequest registrationRequest(
			RegistrationPeriod period,
			EcourseSection section,
			int registrationType) {
		return new CourseRegistrationRequest(
				period.getId(),
				UUID.fromString("b6341d9e-f32c-5353-869c-4adfe2478e2d"),
				section.getId(),
				registrationType);
	}

	private void addHistoricalAttempt(UUID courseId, BigDecimal score) {
		addHistoricalAttempt(
				courseId,
				score,
				UUID.fromString("932ba1e7-ca1b-4609-a015-f874f51c0c60"));
	}

	private void addHistoricalAttempt(UUID courseId, BigDecimal score, UUID historicalSemesterId) {
		LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"));
		RegistrationPeriod historicalPeriod = new RegistrationPeriod();
		historicalPeriod.setName("Đợt ghi danh trước");
		historicalPeriod.setSemesterId(historicalSemesterId);
		historicalPeriod.setStartTime(now.minusDays(50));
		historicalPeriod.setEndTime(now.minusDays(40));
		historicalPeriod.setMinCredits(0);
		historicalPeriod.setMaxCredits(12);
		historicalPeriod.setAllowRetake(true);
		historicalPeriod.setIsOpen(false);
		historicalPeriod.setIsActive(true);
		historicalPeriod = registrationPeriodRepository.save(historicalPeriod);

		UUID courseClassId = UUID.randomUUID();
		UUID componentId = UUID.randomUUID();
		jdbcTemplate.update(
				"INSERT INTO courses_classes (id, course_id, semester_id) VALUES (?, ?, ?)",
				courseClassId,
				courseId,
				historicalSemesterId);
		jdbcTemplate.update(
				"""
				INSERT INTO grade_components
					(id, course_class_id, weight_percentage, is_required, is_active)
				VALUES (?, ?, 100, 1, TRUE)
				""",
				componentId,
				courseClassId);

		CourseRegistration previous = new CourseRegistration();
		previous.setRegistrationPeriodId(historicalPeriod.getId());
		previous.setStudentId(UUID.fromString("b6341d9e-f32c-5353-869c-4adfe2478e2d"));
		previous.setCourseClassId(courseClassId);
		previous.setRegistrationType(1);
		previous.setIsPaid(false);
		previous.setStatus(1);
		previous = courseRegistrationRepository.save(previous);
		jdbcTemplate.update(
				"""
				INSERT INTO student_component_grades
					(id, registration_id, component_id, score, is_active)
				VALUES (?, ?, ?, ?, TRUE)
				""",
				UUID.randomUUID(),
				previous.getId(),
				componentId,
				score);

		jdbcTemplate.update(
				"""
				INSERT INTO grade_scales (id, min_score, max_score, is_pass, is_active)
				VALUES (?, 0, 4.99, FALSE, TRUE), (?, 5, 10, TRUE, TRUE)
				""",
				UUID.randomUUID(),
				UUID.randomUUID());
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

	private String registrationPeriodJson(
			String name,
			LocalDateTime start,
			LocalDateTime end,
			int minCredits,
			int maxCredits) {
		return """
				{
				  "name": "%s",
				  "semesterId": "932ba1e7-ca1b-4609-a015-f874f51c0c59",
				  "startTime": "%s",
				  "endTime": "%s",
				  "minCredits": %d,
				  "maxCredits": %d,
				  "allowRetake": true,
				  "isOpen": true
				}
				""".formatted(name, start, end, minCredits, maxCredits);
	}

	private CourseLookup saveCourse(UUID id, String code) {
		CourseLookup course = new CourseLookup();
		course.setId(id);
		course.setCode(code);
		course.setName(code);
		course.setCredits(java.math.BigDecimal.valueOf(3));
		course.setIsActive(true);
		return courseRepository.save(course);
	}
}
