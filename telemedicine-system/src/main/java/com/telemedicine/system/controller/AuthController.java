package com.telemedicine.system.controller;

import com.telemedicine.system.dto.UserForm;
import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.service.DirectoryService;
import com.telemedicine.system.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final DirectoryService directoryService;

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String registerForm(@ModelAttribute("form") UserForm form, Model model) {
        form.setRole(Role.PATIENT);
        return registerPage(model);
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") UserForm form, BindingResult errors, Model model) {
        if (form.getRole() == Role.ADMIN) {
            errors.rejectValue("role", "forbidden", "Выберите роль: пациент или врач");
        }
        if (errors.hasErrors()) {
            return registerPage(model);
        }
        try {
            userService.create(form, false);
        } catch (BusinessException e) {
            errors.reject("business", e.getMessage());
            return registerPage(model);
        }
        return form.getRole() == Role.DOCTOR ? "redirect:/login?pending" : "redirect:/login?registered";
    }

    private String registerPage(Model model) {
        model.addAttribute("specialties", directoryService.findSpecialties());
        return "register";
    }
}
