package com.example.quanlydaotao.n6.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.RequestMatcher;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Cấu hình bảo mật Spring Security:
 * - Bảo vệ cổng Admin (/, /index.html, /api/v1/**, /api/admin/**) chỉ cho ADMIN.
 * - Bảo vệ cổng Giảng viên (/lecturer/**, /api/lecturer/**) chỉ cho LECTURER.
 * - Bảo vệ cổng Sinh viên (/student/**, /api/student/**) chỉ cho STUDENT.
 * - Dùng Session cookie (HttpOnly, SameSite=Lax) và tắt CSRF cho /api/** để frontend fetch hoạt động mượt mà.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        RequestMatcher apiRequestMatcher = request -> {
            String uri = request.getRequestURI();
            return uri != null && uri.startsWith("/api/");
        };

        http
                .csrf(csrf -> csrf.ignoringRequestMatchers("/api/**"))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/login",
                                "/login.html",
                                "/error",
                                "/favicon.ico",
                                "/assets/**",
                                "/adminlte/**",
                                "/api/auth/login",
                                "/api/auth/logout",
                                "/api/auth/me"
                        ).permitAll()
                        .requestMatchers("/api/admin/**", "/api/v1/**").hasRole("ADMIN")
                        .requestMatchers("/api/lecturer/**").hasRole("LECTURER")
                        .requestMatchers("/api/student/**").hasRole("STUDENT")
                        .requestMatchers("/lecturer", "/lecturer/**").hasRole("LECTURER")
                        .requestMatchers("/student", "/student/**").hasRole("STUDENT")
                        .requestMatchers("/", "/index.html").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        // Nếu chưa đăng nhập gọi API -> trả JSON 401; nếu mở trang web -> chuyển về /login
                        .authenticationEntryPoint((request, response, authException) -> {
                            if (apiRequestMatcher.matches(request)) {
                                writeJsonError(response, HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để tiếp tục");
                            } else {
                                response.sendRedirect("/login");
                            }
                        })
                        // Nếu đã đăng nhập nhưng vào trái quyền -> trả JSON 403 (API) hoặc 403 (trang web)
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            if (apiRequestMatcher.matches(request)) {
                                writeJsonError(response, HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập tài nguyên này");
                            } else {
                                handlePageAccessDenied(request, response);
                            }
                        })
                );

        return http.build();
    }

    private void writeJsonError(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"status\":" + status.value() + ",\"message\":\"" + message + "\"}");
    }

    private void handlePageAccessDenied(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.TEXT_HTML_VALUE);
        response.getWriter().write("""
                <!doctype html>
                <html lang="vi">
                <head><meta charset="UTF-8"><title>403 - Không có quyền truy cập</title></head>
                <body style="font-family:sans-serif;display:flex;align-items:center;justify-content:center;min-height:100vh;background:#f4f6f9;margin:0;">
                  <div style="background:#fff;padding:32px;border-radius:12px;box-shadow:0 8px 24px rgba(0,0,0,.08);text-align:center;max-width:420px;">
                    <h2 style="color:#dc3545;margin-top:0;">403 - Truy cập bị từ chối</h2>
                    <p style="color:#555;">Tài khoản hiện tại không có quyền truy cập cổng này.</p>
                    <a href="/login" style="display:inline-block;margin-top:12px;padding:10px 20px;background:#0d6efd;color:#fff;text-decoration:none;border-radius:8px;">Về đúng cổng của bạn</a>
                  </div>
                </body>
                </html>
                """);
    }
}
