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
            String target = principal.isMustChangePassword()
                    ? "/change-password"
                    : AuthService.resolveRedirectUrl(principal.getRole());
            return "redirect:" + target;
        }
        return "forward:/login.html";
    }

    @GetMapping({"/student", "/student/"})
    public String studentPortal(@AuthenticationPrincipal AppUserPrincipal principal) {
        if (principal != null && principal.isMustChangePassword()) {
            return "redirect:/change-password";
        }
        return "forward:/student/index.html";
    }

    @GetMapping({"/lecturer", "/lecturer/"})
    public String lecturerPortal(@AuthenticationPrincipal AppUserPrincipal principal) {
        if (principal != null && principal.isMustChangePassword()) {
            return "redirect:/change-password";
        }
        return "forward:/lecturer/index.html";
    }
}
