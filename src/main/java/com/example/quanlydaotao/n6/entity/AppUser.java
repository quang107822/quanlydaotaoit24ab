package com.example.quanlydaotao.n6.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Data;
import org.hibernate.annotations.Nationalized;

/**
 * Tài khoản đăng nhập thống nhất cho 3 cổng (Phòng đào tạo, Giảng viên, Sinh viên).
 * Bảng app_users tách riêng khỏi bảng users cũ để tránh xung đột dữ liệu legacy.
 */
@Entity
@Table(name = "app_users", uniqueConstraints = @UniqueConstraint(
        name = "UQ_app_users_email",
        columnNames = "email"))
@Data
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 150)
    private String email;

    @Column(nullable = false, length = 255)
    private String password;

    @Column(name = "full_name", nullable = false, length = 150)
    @Nationalized
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(nullable = false)
    private boolean enabled = true;

    /** Liên kết tới bảng students (nếu role = STUDENT). */
    @Column(name = "student_id")
    private UUID studentId;

    /** Liên kết tới bảng employees (nếu role = LECTURER). */
    @Column(name = "employee_id")
    private UUID employeeId;
        /** Bắt đổi mật khẩu ở lần đăng nhập đầu (tài khoản do admin cấp). */
    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (email != null) {
            email = email.trim().toLowerCase();
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
        if (email != null) {
            email = email.trim().toLowerCase();
        }
    }
}
