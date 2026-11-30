package com.example.quanlydaotao.n6.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.dto.AccountDtos.AccountItem;
import com.example.quanlydaotao.n6.dto.AccountDtos.CreatedAccount;
import com.example.quanlydaotao.n6.dto.AccountDtos.GenerateResult;
import com.example.quanlydaotao.n6.entity.AppUser;
import com.example.quanlydaotao.n6.entity.EmployeeLookup;
import com.example.quanlydaotao.n6.entity.Role;
import com.example.quanlydaotao.n6.entity.StudentLookup;
import com.example.quanlydaotao.n6.repository.AppUserRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * Cấp tài khoản hàng loạt cho giảng viên / sinh viên từ hồ sơ có sẵn.
 * Mật khẩu mặc định = mã giảng viên / mã sinh viên (đã mã hóa BCrypt), tài khoản bị đánh dấu phải đổi mật khẩu.
 * Mỗi tài khoản liên kết đúng hồ sơ qua employee_id / student_id.
 */
@Service
public class AccountProvisioningService {

    private static final String FALLBACK_DOMAIN = "school.edu.vn";
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final int MAX_WARNINGS = 100;

    @PersistenceContext
    private EntityManager em;

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;

    public AccountProvisioningService(AppUserRepository appUserRepository, PasswordEncoder passwordEncoder) {
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
    }

    private record Candidate(UUID id, String code, String fullName, String email) {
    }

    @Transactional
    public GenerateResult generate(Role role, boolean onlyAssigned) {
        List<Candidate> candidates;
        Set<UUID> linked;

        if (role == Role.LECTURER) {
            String jpql = "select e from EmployeeLookup e where e.deletedAt is null"
                    + (onlyAssigned
                            ? " and e.id in (select s.lecturerId from EcourseSection s"
                                    + " where s.lecturerId is not null and s.deletedAt is null)"
                            : "")
                    + " order by e.code";
            candidates = em.createQuery(jpql, EmployeeLookup.class).getResultList().stream()
                    .map(e -> new Candidate(e.getId(), e.getCode(), e.getFullName(), e.getEmail()))
                    .toList();
            linked = new HashSet<>(em.createQuery(
                    "select u.employeeId from AppUser u where u.employeeId is not null", UUID.class)
                    .getResultList());
        } else if (role == Role.STUDENT) {
            candidates = em.createQuery("select st from StudentLookup st order by st.code", StudentLookup.class)
                    .getResultList().stream()
                    .map(s -> new Candidate(s.getId(), s.getCode(), s.getFullName(), s.getEmail()))
                    .toList();
            linked = new HashSet<>(em.createQuery(
                    "select u.studentId from AppUser u where u.studentId is not null", UUID.class)
                    .getResultList());
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Chỉ cấp tài khoản hàng loạt cho LECTURER hoặc STUDENT.");
        }

        Set<String> usedEmails = new HashSet<>(em.createQuery(
                "select lower(u.email) from AppUser u", String.class).getResultList());

        int skippedExisting = 0;
        int skippedNoCode = 0;
        int failed = 0;
        List<String> warnings = new ArrayList<>();
        List<AppUser> toSave = new ArrayList<>();
        List<CreatedAccount> created = new ArrayList<>();

        for (Candidate c : candidates) {
            if (linked.contains(c.id())) {
                skippedExisting++;
                continue;
            }
            if (c.code() == null || c.code().isBlank()) {
                skippedNoCode++;
                warn(warnings, "Bỏ qua hồ sơ không có mã: " + c.fullName());
                continue;
            }
            String email = pickEmail(c, usedEmails, warnings);
            if (email == null) {
                failed++;
                warn(warnings, "Không tạo được email cho " + c.code() + " (trùng cả email mặc định).");
                continue;
            }

            AppUser u = new AppUser();
            u.setEmail(email);
            u.setPassword(passwordEncoder.encode(c.code().trim()));
            u.setFullName(c.fullName() == null || c.fullName().isBlank() ? c.code() : c.fullName());
            u.setRole(role);
            u.setEnabled(true);
            u.setMustChangePassword(true);
            if (role == Role.LECTURER) {
                u.setEmployeeId(c.id());
            } else {
                u.setStudentId(c.id());
            }
            toSave.add(u);
            usedEmails.add(email);
            created.add(new CreatedAccount(c.code(), u.getFullName(), email));
        }

        appUserRepository.saveAll(toSave);
        return new GenerateResult(created.size(), skippedExisting, skippedNoCode, failed, warnings, created);
    }

    /** Đặt lại mật khẩu về mặc định (= mã giảng viên / sinh viên) và bắt đổi lại lần đăng nhập sau. */
    @Transactional
    public void resetPassword(UUID userId) {
        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tài khoản."));

        String code = null;
        if (user.getRole() == Role.LECTURER && user.getEmployeeId() != null) {
            EmployeeLookup e = em.find(EmployeeLookup.class, user.getEmployeeId());
            code = e == null ? null : e.getCode();
        } else if (user.getRole() == Role.STUDENT && user.getStudentId() != null) {
            StudentLookup s = em.find(StudentLookup.class, user.getStudentId());
            code = s == null ? null : s.getCode();
        }
        if (code == null || code.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Tài khoản không có mã hồ sơ để đặt mật khẩu mặc định.");
        }

        user.setPassword(passwordEncoder.encode(code.trim()));
        user.setMustChangePassword(true);
        appUserRepository.save(user);
    }

    @Transactional(readOnly = true)
    public List<AccountItem> list(Role role, String keyword) {
        String kw = keyword == null ? "" : keyword.trim();
        StringBuilder jpql = new StringBuilder("select u from AppUser u where 1 = 1");
        if (role != null) {
            jpql.append(" and u.role = :role");
        }
        if (!kw.isEmpty()) {
            jpql.append(" and (lower(u.email) like lower(concat('%', :kw, '%'))")
                    .append(" or lower(u.fullName) like lower(concat('%', :kw, '%')))");
        }
        jpql.append(" order by u.email");

        var query = em.createQuery(jpql.toString(), AppUser.class).setMaxResults(200);
        if (role != null) {
            query.setParameter("role", role);
        }
        if (!kw.isEmpty()) {
            query.setParameter("kw", kw);
        }
        return query.getResultList().stream()
                .map(u -> new AccountItem(u.getId(), u.getEmail(), u.getFullName(), u.getRole(),
                        u.isEnabled(), u.isMustChangePassword(), u.getStudentId(), u.getEmployeeId()))
                .toList();
    }

    private String pickEmail(Candidate c, Set<String> used, List<String> warnings) {
        String own = c.email() == null ? "" : c.email().trim().toLowerCase();
        if (EMAIL.matcher(own).matches() && !used.contains(own)) {
            return own;
        }
        String fallback = c.code().trim().toLowerCase().replaceAll("[^a-z0-9._-]", "") + "@" + FALLBACK_DOMAIN;
        if (used.contains(fallback)) {
            return null;
        }
        warn(warnings, c.code() + ": " + (own.isEmpty() ? "hồ sơ không có email" : "email trống hoặc trùng (" + own + ")")
                + ", dùng " + fallback);
        return fallback;
    }

    private void warn(List<String> warnings, String message) {
        if (warnings.size() < MAX_WARNINGS) {
            warnings.add(message);
        }
    }
}