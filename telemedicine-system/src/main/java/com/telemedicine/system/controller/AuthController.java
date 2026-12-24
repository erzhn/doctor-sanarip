package com.telemedicine.system.controller;

import com.telemedicine.system.model.Doctor;
import com.telemedicine.system.model.User;
import com.telemedicine.system.service.DoctorService;
import com.telemedicine.system.service.UserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class AuthController {

    private final UserService userService;
    private final DoctorService doctorService;

    public AuthController(UserService userService, DoctorService doctorService) {
        this.userService = userService;
        this.doctorService = doctorService;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String registerForm() {
        return "register";
    }

    @PostMapping("/register")
    public String register(
            @RequestParam String username,
            @RequestParam String password,
            @RequestParam String fullName,
            @RequestParam String role,
            @RequestParam(required = false) String specialty,
            @RequestParam(required = false) String bio,
            Model model
    ) {
        if (userService.existsByUsername(username)) {
            model.addAttribute("error", "Пользователь с таким именем уже существует");
            return "register";
        }

        if (!"PATIENT".equals(role) && !"DOCTOR".equals(role)) {
            model.addAttribute("error", "Некорректная роль");
            return "register";
        }

        User user = User.builder()
                .username(username.trim())
                .password(password)
                .fullName(fullName.trim())
                .role(role)
                .build();

        User savedUser = userService.registerUser(user);

        if ("DOCTOR".equals(role)) {
            if (specialty == null || specialty.trim().isEmpty()) {
                model.addAttribute("error", "Для врача обязательно указать специальность");
                return "register";
            }

            Doctor doctor = Doctor.builder()
                    .user(savedUser)
                    .specialty(specialty.trim())
                    .bio(bio)
                    .rating(0.0)
                    .build();

            doctorService.createDoctor(doctor);
        }

        return "redirect:/login?registered";
    }
}
