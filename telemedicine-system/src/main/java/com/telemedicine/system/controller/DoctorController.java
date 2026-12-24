package com.telemedicine.system.controller;

import com.telemedicine.system.model.Doctor;
import com.telemedicine.system.model.User;
import com.telemedicine.system.service.AppointmentService;
import com.telemedicine.system.service.DoctorService;
import com.telemedicine.system.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Controller
@RequestMapping("/doctor")
public class DoctorController {

    private final AppointmentService appointmentService;
    private final UserService userService;
    private final DoctorService doctorService;

    public DoctorController(
            AppointmentService appointmentService,
            UserService userService,
            DoctorService doctorService
    ) {
        this.appointmentService = appointmentService;
        this.userService = userService;
        this.doctorService = doctorService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        User doctorUser = userService.findByUsername(authentication.getName()).orElseThrow();
        Doctor doctor = doctorService.findByUserId(doctorUser.getId()).orElseThrow();

        List<?> appointments = appointmentService.findByDoctorId(doctor.getId());

        model.addAttribute("appointments", appointments);
        model.addAttribute("doctorName", doctorUser.getFullName());
        return "doctor/dashboard";
    }

    @PostMapping("/confirm-appointment/{id}")
    public String confirmAppointment(@PathVariable Long id, Authentication authentication) {
        User doctorUser = userService.findByUsername(authentication.getName()).orElseThrow();
        Doctor doctor = doctorService.findByUserId(doctorUser.getId()).orElseThrow();

        boolean ok = appointmentService.confirmAsDoctor(id, doctor.getId());
        return ok
                ? "redirect:/doctor/dashboard?confirmed"
                : "redirect:/doctor/dashboard?forbidden";
    }

    @PostMapping("/complete-appointment/{id}")
    public String completeAppointment(@PathVariable Long id, Authentication authentication) {
        User doctorUser = userService.findByUsername(authentication.getName()).orElseThrow();
        Doctor doctor = doctorService.findByUserId(doctorUser.getId()).orElseThrow();

        boolean ok = appointmentService.completeAsDoctor(id, doctor.getId());
        return ok
                ? "redirect:/doctor/dashboard?completed"
                : "redirect:/doctor/dashboard?forbidden";
    }
}
