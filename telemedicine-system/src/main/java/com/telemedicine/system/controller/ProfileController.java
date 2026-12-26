package com.telemedicine.system.controller;

import com.telemedicine.system.dto.DoctorProfileForm;
import com.telemedicine.system.dto.PasswordForm;
import com.telemedicine.system.dto.ProfileForm;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.DirectoryService;
import com.telemedicine.system.service.DoctorService;
import com.telemedicine.system.service.UserService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final UserService userService;
    private final DoctorService doctorService;
    private final DirectoryService directoryService;

    @GetMapping
    public String profile(@AuthenticationPrincipal UserPrincipal user, Model model) {
        return page(user, model);
    }

    @PostMapping
    public String update(@AuthenticationPrincipal UserPrincipal user,
                         @Valid @ModelAttribute("profileForm") ProfileForm form, BindingResult errors,
                         Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return page(user, model);
        }
        userService.updateProfile(user.getId(), form);
        flash.addFlashAttribute("flashMessage", "Профиль сохранён");
        return "redirect:/profile";
    }

    @PostMapping("/doctor")
    @PreAuthorize("hasRole('DOCTOR')")
    public String updateDoctor(@AuthenticationPrincipal UserPrincipal user,
                               @Valid @ModelAttribute("doctorForm") DoctorProfileForm form, BindingResult errors,
                               Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return page(user, model);
        }
        boolean needsReview = doctorService.updateProfile(user.getId(), form);
        flash.addFlashAttribute("flashMessage", needsReview
                ? "Данные сохранены. Пациенты увидят вас снова, когда администратор проверит новую специальность."
                : "Данные врача сохранены");
        return "redirect:/profile";
    }

    @PostMapping("/password")
    public String changePassword(@AuthenticationPrincipal UserPrincipal user, HttpSession session,
                                 @Valid PasswordForm form, BindingResult errors, RedirectAttributes flash) {
        FormErrors.throwFirst(errors);
        userService.changePassword(user.getId(), form, session.getId());
        flash.addFlashAttribute("flashMessage", "Пароль изменён. На других устройствах нужно войти заново.");
        return "redirect:/profile";
    }

    private String page(UserPrincipal user, Model model) {
        if (!model.containsAttribute("profileForm")) {
            model.addAttribute("profileForm", new ProfileForm(userService.getById(user.getId())));
        }
        if (user.getRole() == Role.DOCTOR) {
            if (!model.containsAttribute("doctorForm")) {
                model.addAttribute("doctorForm", new DoctorProfileForm(doctorService.getByUserId(user.getId())));
            }
            model.addAttribute("specialties", directoryService.findSpecialties());
        }
        return "profile";
    }
}
