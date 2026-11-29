package com.example.quanlydaotao;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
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

import com.example.quanlydaotao.n6.QuanlydaotaoApplication;
import com.example.quanlydaotao.n6.entity.AppUser;
import com.example.quanlydaotao.n6.entity.Role;
import com.example.quanlydaotao.n6.repository.AppUserRepository;

@SpringBootTest(classes = QuanlydaotaoApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc
class AuthAndSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void seedTestUsers() {
        createIfMissing("admin@school.edu.vn", "Admin@123", "Phòng Đào tạo", Role.ADMIN);
        createIfMissing("teacher@school.edu.vn", "Teacher@123", "Giảng viên Test", Role.LECTURER);
        createIfMissing("student@school.edu.vn", "Student@123", "Sinh viên Test", Role.STUDENT);
    }

    private void createIfMissing(String email, String rawPassword, String fullName, Role role) {
        if (appUserRepository.existsByEmailIgnoreCase(email)) {
            return;
        }
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setFullName(fullName);
        user.setRole(role);
        user.setEnabled(true);
        appUserRepository.save(user);
    }

    @Test
    void unauthenticatedRequestsAreBlockedOrRedirectedToLogin() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/api/v1/lookups/courses"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginFailsWithWrongPasswordOrWrongRoleTab() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@school.edu.vn","password":"WrongPassword","role":"ADMIN"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Email hoặc mật khẩu không chính xác."));

        // Sinh viên chọn nhầm tab Giảng viên -> bị chặn
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"student@school.edu.vn","password":"Student@123","role":"LECTURER"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginAllThreeRolesEnforcePortalAuthorizationAndLogout() throws Exception {
        // 1. ADMIN
        MockHttpSession adminSession = loginAndGetSession("admin@school.edu.vn", "Admin@123", "ADMIN", "/#sections");
        mockMvc.perform(get("/api/v1/lookups/courses").session(adminSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/student/me").session(adminSession))
                .andExpect(status().isForbidden());

        // 2. LECTURER
        MockHttpSession lecturerSession = loginAndGetSession("teacher@school.edu.vn", "Teacher@123", "LECTURER", "/lecturer/");
        mockMvc.perform(get("/api/lecturer/me").session(lecturerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("teacher@school.edu.vn"));
        mockMvc.perform(get("/api/v1/lookups/courses").session(lecturerSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/student/me").session(lecturerSession))
                .andExpect(status().isForbidden());

        // 3. STUDENT
        MockHttpSession studentSession = loginAndGetSession("student@school.edu.vn", "Student@123", "STUDENT", "/student/");
        mockMvc.perform(get("/api/student/me").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("student@school.edu.vn"));
        mockMvc.perform(get("/api/v1/lookups/courses").session(studentSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/lecturer/me").session(studentSession))
                .andExpect(status().isForbidden());

        // 4. LOGOUT
        mockMvc.perform(post("/api/auth/logout").session(studentSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/me").session(studentSession))
                .andExpect(status().isUnauthorized());
    }

    private MockHttpSession loginAndGetSession(
            String email,
            String password,
            String role,
            String expectedRedirect) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s","role":"%s"}
                                """.formatted(email, password, role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value(role))
                .andExpect(jsonPath("$.redirectUrl").value(expectedRedirect))
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
