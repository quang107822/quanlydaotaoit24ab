package com.example.quanlydaotao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.example.quanlydaotao.n6.QuanlydaotaoApplication;
import com.example.quanlydaotao.n6.dto.AccountDtos.GenerateResult;
import com.example.quanlydaotao.n6.entity.AppUser;
import com.example.quanlydaotao.n6.entity.EmployeeLookup;
import com.example.quanlydaotao.n6.entity.ListStudent;
import com.example.quanlydaotao.n6.entity.RegistrationPeriod;
import com.example.quanlydaotao.n6.entity.Role;
import com.example.quanlydaotao.n6.entity.StudentLookup;
import com.example.quanlydaotao.n6.repository.AppUserRepository;
import com.example.quanlydaotao.n6.repository.ListStudentRepository;
import com.example.quanlydaotao.n6.repository.RegistrationPeriodRepository;
import com.example.quanlydaotao.n6.service.AccountProvisioningService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@SpringBootTest(classes = QuanlydaotaoApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class AccountGenerationTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    AccountProvisioningService provisioningService;
    @Autowired
    AppUserRepository appUserRepository;
    @Autowired
    ListStudentRepository listStudentRepository;
    @Autowired
    RegistrationPeriodRepository periodRepository;
    @Autowired
    PasswordEncoder passwordEncoder;
    @PersistenceContext
    EntityManager em;

    private StudentLookup newStudent(String code, String name, String email) {
        StudentLookup s = new StudentLookup();
        s.setId(UUID.randomUUID());
        s.setCode(code);
        s.setFullName(name);
        s.setEmail(email);
        em.persist(s);
        return s;
    }

    private EmployeeLookup newEmployee(String code, String name, String email) {
        EmployeeLookup e = new EmployeeLookup();
        e.setId(UUID.randomUUID());
        e.setCode(code);
        e.setFullName(name);
        e.setEmail(email);
        em.persist(e);
        return e;
    }

    private RegistrationPeriod newOpenPeriod(String name) {
        RegistrationPeriod p = new RegistrationPeriod();
        p.setName(name);
        p.setSemesterId(UUID.randomUUID());
        p.setStartTime(LocalDateTime.now().minusDays(1));
        p.setEndTime(LocalDateTime.now().plusDays(7));
        p.setIsOpen(true);
        p.setIsActive(true);
        return periodRepository.save(p);
    }

    private AppUser newUser(String email, String rawPassword, Role role, UUID studentId, UUID employeeId) {
        AppUser u = new AppUser();
        u.setEmail(email);
        u.setPassword(passwordEncoder.encode(rawPassword));
        u.setFullName(email);
        u.setRole(role);
        u.setEnabled(true);
        u.setStudentId(studentId);
        u.setEmployeeId(employeeId);
        return appUserRepository.save(u);
    }

    private MockHttpSession login(String email, String password, Role role) throws Exception {
        String body = "{\"email\":\"" + email + "\",\"password\":\"" + password + "\",\"role\":\"" + role.name() + "\"}";
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }

    @Test
    void a_generateStudentTaoDungRoleStudentIdVaMatKhauBCrypt() {
        StudentLookup s1 = newStudent("SV001", "Nguyễn Văn A", "sv001@test.edu.vn");
        StudentLookup s2 = newStudent("SV002", "Trần Thị B", "sv002@test.edu.vn");

        GenerateResult r = provisioningService.generate(Role.STUDENT, false);

        assertEquals(2, r.created());
        AppUser u1 = appUserRepository.findByEmailIgnoreCase("sv001@test.edu.vn").orElseThrow();
        AppUser u2 = appUserRepository.findByEmailIgnoreCase("sv002@test.edu.vn").orElseThrow();
        assertEquals(Role.STUDENT, u1.getRole());
        assertEquals(s1.getId(), u1.getStudentId());
        assertNotEquals("SV001", u1.getPassword());
        assertTrue(u1.getPassword().startsWith("$2"));
        assertTrue(passwordEncoder.matches("SV001", u1.getPassword()));
        assertEquals(s2.getId(), u2.getStudentId());
    }

    @Test
    void b_goiGenerateLanHaiKhongTaoTrung() {
        newStudent("SV010", "Lê Văn C", "sv010@test.edu.vn");

        GenerateResult first = provisioningService.generate(Role.STUDENT, false);
        GenerateResult second = provisioningService.generate(Role.STUDENT, false);

        assertEquals(1, first.created());
        assertEquals(0, second.created());
        assertEquals(1, second.skippedExisting());
    }

    @Test
    void c_emailTrongHoacTrungDungMaSchoolEduVn() {
        newStudent("SV020", "SV 1", "dup@test.edu.vn");
        newStudent("SV021", "SV 2", "dup@test.edu.vn");
        newStudent("SV022", "SV 3", "   ");

        GenerateResult r = provisioningService.generate(Role.STUDENT, false);

        assertEquals(3, r.created());
        assertTrue(appUserRepository.existsByEmailIgnoreCase("dup@test.edu.vn"));
        assertTrue(appUserRepository.existsByEmailIgnoreCase("sv021@school.edu.vn"));
        assertTrue(appUserRepository.existsByEmailIgnoreCase("sv022@school.edu.vn"));
    }

    @Test
    void d_generateLecturerTaoDungRoleVaEmployeeId() {
        EmployeeLookup e = newEmployee("GV100", "Giảng viên A", "gv100@test.edu.vn");

        GenerateResult r = provisioningService.generate(Role.LECTURER, false);

        assertEquals(1, r.created());
        AppUser u = appUserRepository.findByEmailIgnoreCase("gv100@test.edu.vn").orElseThrow();
        assertEquals(Role.LECTURER, u.getRole());
        assertEquals(e.getId(), u.getEmployeeId());
        assertTrue(passwordEncoder.matches("GV100", u.getPassword()));
    }

    @Test
    void e_taoTaiKhoanStudentTuThemListStudentsChoDotDangMoVaKhongTrung() {
        RegistrationPeriod openPeriod = newOpenPeriod("Đợt ĐKHK1");
        StudentLookup s1 = newStudent("SV030", "SV Đợt Mở 1", "sv030@test.edu.vn");

        provisioningService.generate(Role.STUDENT, false);
        List<ListStudent> list1 = listStudentRepository
                .findByRegistrationPeriodIdAndIsActiveTrueAndDeletedAtIsNullOrderByCreatedAtDesc(openPeriod.getId());
        assertEquals(1, list1.size());
        assertEquals(s1.getId(), list1.get(0).getStudentId());

        // Chạy lại không tạo trùng dòng list_students
        provisioningService.generate(Role.STUDENT, false);
        List<ListStudent> list2 = listStudentRepository
                .findByRegistrationPeriodIdAndIsActiveTrueAndDeletedAtIsNullOrderByCreatedAtDesc(openPeriod.getId());
        assertEquals(1, list2.size());
    }

    @Test
    void f_dangNhapLanDauPhaiDoiMatKhauVaTatCoKhiDoiHopLe() throws Exception {
        newStudent("SV040", "SV Đổi MK", "sv040@test.edu.vn");
        provisioningService.generate(Role.STUDENT, false);

        AppUser created = appUserRepository.findByEmailIgnoreCase("sv040@test.edu.vn").orElseThrow();
        assertTrue(created.isMustChangePassword());

        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"sv040@test.edu.vn\",\"password\":\"SV040\",\"role\":\"STUDENT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.redirectUrl").value("/change-password"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginRes.getRequest().getSession(false);

        // Mật khẩu mới dưới 8 ký tự -> 400
        mockMvc.perform(post("/api/account/change-password")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"SV040\",\"newPassword\":\"1234567\"}"))
                .andExpect(status().isBadRequest());

        // Mật khẩu mới >= 8 ký tự -> 200 và tắt cờ
        mockMvc.perform(post("/api/account/change-password")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"SV040\",\"newPassword\":\"MatKhauMoi123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.redirectUrl").value("/student/"));

        AppUser updated = appUserRepository.findByEmailIgnoreCase("sv040@test.edu.vn").orElseThrow();
        assertFalse(updated.isMustChangePassword());
        assertTrue(passwordEncoder.matches("MatKhauMoi123", updated.getPassword()));
    }

    @Test
    void g_resetPasswordDatLaiVeMaVaBatLaiCo() throws Exception {
        newUser("admin-test@school.edu.vn", "Admin@123", Role.ADMIN, null, null);
        newStudent("SV050", "SV Reset", "sv050@test.edu.vn");
        provisioningService.generate(Role.STUDENT, false);
        AppUser u = appUserRepository.findByEmailIgnoreCase("sv050@test.edu.vn").orElseThrow();
        u.setPassword(passwordEncoder.encode("MatKhauCu123"));
        u.setMustChangePassword(false);
        appUserRepository.save(u);

        MockHttpSession adminSession = login("admin-test@school.edu.vn", "Admin@123", Role.ADMIN);
        mockMvc.perform(post("/api/admin/accounts/" + u.getId() + "/reset-password").session(adminSession))
                .andExpect(status().isOk());

        AppUser after = appUserRepository.findById(u.getId()).orElseThrow();
        assertTrue(after.isMustChangePassword());
        assertTrue(passwordEncoder.matches("SV050", after.getPassword()));
    }

    @Test
    void h_studentVaLecturerGoiApiAdminAccountsBi403() throws Exception {
        StudentLookup st = newStudent("SV060", "SV Quyền", "sv060@test.edu.vn");
        EmployeeLookup emp = newEmployee("GV060", "GV Quyền", "gv060@test.edu.vn");
        newUser("sv060@test.edu.vn", "Student@123", Role.STUDENT, st.getId(), null);
        newUser("gv060@test.edu.vn", "Teacher@123", Role.LECTURER, null, emp.getId());

        MockHttpSession studentSession = login("sv060@test.edu.vn", "Student@123", Role.STUDENT);
        mockMvc.perform(post("/api/admin/accounts/generate?type=STUDENT").session(studentSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/accounts").session(studentSession))
                .andExpect(status().isForbidden());

        MockHttpSession lecturerSession = login("gv060@test.edu.vn", "Teacher@123", Role.LECTURER);
        mockMvc.perform(post("/api/admin/accounts/generate?type=LECTURER").session(lecturerSession))
                .andExpect(status().isForbidden());
    }
}
