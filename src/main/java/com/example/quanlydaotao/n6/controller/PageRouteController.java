package com.example.quanlydaotao.n6.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import com.example.quanlydaotao.n6.security.AppUserPrincipal;
import com.example.quanlydaotao.n6.service.AuthService;

/**
 * Điều hướng các trang HTML tĩnh (/login, /student/, /lecturer/).
 */
@Controller
public class PageRouteController {

    @GetMapping("/login")
    public String loginPage(@AuthenticationPrincipal AppUserPrincipal principal) {
        if (principal != null) {
            return "redirect:" + AuthService.resolveRedirectUrl(principal.getRole());
        }
        return "forward:/login.html";
    }

    @GetMapping({"/student", "/student/"})
    public String studentPortal() {
        return "forward:/student/index.html";
    }

    @GetMapping({"/lecturer", "/lecturer/"})
    public String lecturerPortal() {
        return "forward:/lecturer/index.html";
    }
}
