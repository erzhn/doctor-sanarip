package com.telemedicine.system.controller;

import com.telemedicine.system.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    @GetMapping("/")
    public String index() {
        return "index";
    }

    /** После входа: кабинет по роли. */
    @GetMapping("/home")
    public String home(@AuthenticationPrincipal UserPrincipal user) {
        return "redirect:" + dashboardOf(user);
    }

    public static String dashboardOf(UserPrincipal user) {
        if (user == null) {
            return "/login";
        }
        return switch (user.getRole()) {
            case PATIENT -> "/patient/dashboard";
            case DOCTOR -> "/doctor/dashboard";
            case ADMIN -> "/admin/dashboard";
        };
    }
}
