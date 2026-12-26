package com.telemedicine.system.controller;

import com.telemedicine.system.dto.MedicineForm;
import com.telemedicine.system.dto.UserForm;
import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.AppointmentService;
import com.telemedicine.system.service.DirectoryService;
import com.telemedicine.system.service.DoctorService;
import com.telemedicine.system.service.PharmacyService;
import com.telemedicine.system.service.StatsService;
import com.telemedicine.system.service.UserService;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private static final int LATEST_APPOINTMENTS = 100;

    private final StatsService statsService;
    private final UserService userService;
    private final DoctorService doctorService;
    private final AppointmentService appointmentService;
    private final PharmacyService pharmacyService;
    private final DirectoryService directoryService;

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        model.addAttribute("stats", statsService.collect());
        return "admin/dashboard";
    }

    // ---------- Пользователи ----------

    @GetMapping("/users")
    public String users(@ModelAttribute("form") UserForm form, Model model) {
        return usersPage(model);
    }

    @PostMapping("/users")
    public String createUser(@Valid @ModelAttribute("form") UserForm form, BindingResult errors,
                             Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return usersPage(model);
        }
        try {
            userService.create(form, true);
        } catch (BusinessException e) {
            errors.reject("business", e.getMessage());
            return usersPage(model);
        }
        flash.addFlashAttribute("flashMessage", "Пользователь создан");
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/enabled")
    public String setEnabled(@AuthenticationPrincipal UserPrincipal admin, @PathVariable Long id,
                             @RequestParam boolean value, RedirectAttributes flash) {
        int cancelled = userService.setEnabled(admin.getId(), id, value);
        String message = value ? "Пользователь разблокирован" : "Пользователь заблокирован";
        flash.addFlashAttribute("flashMessage", cancelled == 0 ? message : message + ". Отменено записей: " + cancelled);
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/role")
    public String changeRole(@AuthenticationPrincipal UserPrincipal admin, @PathVariable Long id,
                             @RequestParam Role role, RedirectAttributes flash) {
        userService.changeRole(admin.getId(), id, role);
        flash.addFlashAttribute("flashMessage", "Роль изменена");
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/approve")
    public String approveDoctor(@PathVariable Long id, @RequestParam Long specialtyId, RedirectAttributes flash) {
        doctorService.approve(id, specialtyId);
        flash.addFlashAttribute("flashMessage", "Врач подтверждён и виден пациентам");
        return "redirect:/admin/users";
    }

    private String usersPage(Model model) {
        model.addAttribute("users", userService.findAll());
        model.addAttribute("doctors", doctorService.findAllByUserId());
        model.addAttribute("specialties", directoryService.findSpecialties());
        model.addAttribute("roles", Role.values());
        return "admin/users";
    }

    // ---------- Записи и заказы ----------

    @GetMapping("/appointments")
    public String appointments(Model model) {
        model.addAttribute("appointments", appointmentService.findLatest(LATEST_APPOINTMENTS));
        model.addAttribute("limit", LATEST_APPOINTMENTS);
        return "admin/appointments";
    }

    @GetMapping("/orders")
    public String orders(Model model) {
        model.addAttribute("orders", pharmacyService.findAllOrders());
        return "admin/orders";
    }

    @PostMapping("/orders/{id}/advance")
    public String advanceOrder(@PathVariable Long id) {
        pharmacyService.advance(id);
        return "redirect:/admin/orders";
    }

    @PostMapping("/orders/{id}/cancel")
    public String cancelOrder(@PathVariable Long id) {
        pharmacyService.cancelByAdmin(id);
        return "redirect:/admin/orders";
    }

    // ---------- Справочники ----------

    @GetMapping("/directories")
    public String directories(Model model) {
        model.addAttribute("specialties", directoryService.findSpecialties());
        model.addAttribute("medicines", directoryService.findMedicines());
        return "admin/directories";
    }

    @PostMapping("/specialties")
    public String addSpecialty(@RequestParam String name, RedirectAttributes flash) {
        directoryService.addSpecialty(name);
        flash.addFlashAttribute("flashMessage", "Специальность добавлена");
        return "redirect:/admin/directories";
    }

    @PostMapping("/specialties/{id}/delete")
    public String deleteSpecialty(@PathVariable Long id, RedirectAttributes flash) {
        directoryService.deleteSpecialty(id);
        flash.addFlashAttribute("flashMessage", "Специальность удалена");
        return "redirect:/admin/directories";
    }

    @PostMapping("/medicines")
    public String addMedicine(@Valid MedicineForm form, BindingResult errors, RedirectAttributes flash) {
        FormErrors.throwFirst(errors);
        directoryService.addMedicine(form);
        flash.addFlashAttribute("flashMessage", "Лекарство добавлено");
        return "redirect:/admin/directories";
    }

    @PostMapping("/medicines/{id}/price")
    public String updatePrice(@PathVariable Long id, @RequestParam BigDecimal price, RedirectAttributes flash) {
        directoryService.updatePrice(id, price);
        flash.addFlashAttribute("flashMessage", "Цена обновлена");
        return "redirect:/admin/directories";
    }

    @PostMapping("/medicines/{id}/active")
    public String setMedicineActive(@PathVariable Long id, @RequestParam boolean value, RedirectAttributes flash) {
        directoryService.setMedicineActive(id, value);
        flash.addFlashAttribute("flashMessage", value ? "Лекарство снова в продаже" : "Лекарство снято с продажи");
        return "redirect:/admin/directories";
    }
}
