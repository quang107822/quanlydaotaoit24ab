package com.example.quanlydaotao.n6.service;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.dto.AuthDtos.LoginRequest;
import com.example.quanlydaotao.n6.dto.AuthDtos.UserProfileResponse;
import com.example.quanlydaotao.n6.entity.AppUser;
import com.example.quanlydaotao.n6.entity.EmployeeLookup;
import com.example.quanlydaotao.n6.entity.Role;
import com.example.quanlydaotao.n6.entity.StudentLookup;
import com.example.quanlydaotao.n6.repository.AppUserRepository;
import com.example.quanlydaotao.n6.repository.EmployeeLookupRepository;
import com.example.quanlydaotao.n6.repository.StudentLookupRepository;
import com.example.quanlydaotao.n6.security.AppUserPrincipal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@Service
public class AuthService {

    private final AppUserRepository appUserRepository;
    private final StudentLookupRepository studentRepository;
    private final EmployeeLookupRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;

    private final SecurityContextHolderStrategy securityContextHolderStrategy =
            SecurityContextHolder.getContextHolderStrategy();
    private final SecurityContextRepository securityContextRepository =
            new HttpSessionSecurityContextRepository();

    public AuthService(
            AppUserRepository appUserRepository,
            StudentLookupRepository studentRepository,
            EmployeeLookupRepository employeeRepository,
            PasswordEncoder passwordEncoder) {
        this.appUserRepository = appUserRepository;
        this.studentRepository = studentRepository;
        this.employeeRepository = employeeRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Xác thực đăng nhập theo email, mật khẩu (BCrypt) và tab vai trò.
     * Trả về thông báo chung chung nếu sai email hoặc mật khẩu để tránh lộ thông tin tài khoản.
     */
    public UserProfileResponse login(
            LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        if (request == null || !StringUtils.hasText(request.email()) || !StringUtils.hasText(request.password())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng nhập đầy đủ email và mật khẩu.");
        }
        if (request.role() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng chọn vai trò đăng nhập.");
        }

        String normalizedEmail = request.email().trim().toLowerCase();
        AppUser user = appUserRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Email hoặc mật khẩu không chính xác."));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Email hoặc mật khẩu không chính xác.");
        }

        if (!user.isEnabled()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Tài khoản của bạn đã bị khóa. Vui lòng liên hệ Phòng đào tạo.");
        }

        if (user.getRole() != request.role()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Tài khoản không thuộc vai trò đã chọn. Vui lòng chọn đúng tab vai trò.");
        }

        // Lưu phiên đăng nhập vào Spring SecurityContext và HttpSession
        AppUserPrincipal principal = new AppUserPrincipal(user);
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContext context = securityContextHolderStrategy.createEmptyContext();
        context.setAuthentication(authentication);
        securityContextHolderStrategy.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        return buildProfileResponse(principal);
    }

    public void logout(HttpServletRequest httpRequest) {
        securityContextHolderStrategy.clearContext();
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    public UserProfileResponse buildProfileResponse(AppUserPrincipal principal) {
        String studentCode = null;
        if (principal.getStudentId() != null) {
            studentCode = studentRepository.findFirstById(principal.getStudentId())
                    .map(StudentLookup::getCode)
                    .orElse(null);
        }

        String employeeCode = null;
        if (principal.getEmployeeId() != null) {
            employeeCode = employeeRepository.findByIdAndDeletedAtIsNull(principal.getEmployeeId())
                    .map(EmployeeLookup::getCode)
                    .orElse(null);
        }

        return new UserProfileResponse(
                principal.getId(),
                principal.getEmail(),
                principal.getFullName(),
                principal.getRole(),
                resolveRedirectUrl(principal.getRole()),
                principal.getStudentId(),
                studentCode,
                principal.getEmployeeId(),
                employeeCode
        );
    }

    public static String resolveRedirectUrl(Role role) {
        if (role == null) {
            return "/login";
        }
        return switch (role) {
            case ADMIN -> "/#sections";
            case LECTURER -> "/lecturer/";
            case STUDENT -> "/student/";
        };
    }
}
