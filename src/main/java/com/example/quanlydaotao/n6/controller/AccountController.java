package com.example.quanlydaotao.n6.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.quanlydaotao.n6.dto.AuthDtos.ChangePasswordRequest;
import com.example.quanlydaotao.n6.security.AppUserPrincipal;
import com.example.quanlydaotao.n6.service.AuthService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("/api/account")
public class AccountController {

    private final AuthService authService;

    public AccountController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/change-password")
    public ResponseEntity<Map<String, String>> changePassword(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @RequestBody ChangePasswordRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        String redirectUrl = authService.changePassword(principal, request, httpRequest, httpResponse);
        return ResponseEntity.ok(Map.of(
                "message", "Đổi mật khẩu thành công.",
                "redirectUrl", redirectUrl
        ));
    }
}
