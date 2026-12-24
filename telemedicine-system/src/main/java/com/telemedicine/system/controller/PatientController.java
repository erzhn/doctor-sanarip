package com.telemedicine.system.controller;

import com.telemedicine.system.dto.MonthlyChart;
import com.telemedicine.system.dto.ReviewForm;
import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.AppointmentStatus;
import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.AppointmentService;
import com.telemedicine.system.service.DirectoryService;
import com.telemedicine.system.service.DoctorService;
import com.telemedicine.system.service.MedicalRecordService;
import com.telemedicine.system.service.ReviewService;
import com.telemedicine.system.service.SlotService;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/patient")
@RequiredArgsConstructor
public class PatientController {

    private final DoctorService doctorService;
    private final SlotService slotService;
    private final AppointmentService appointmentService;
    private final MedicalRecordService medicalRecordService;
    private final ReviewService reviewService;
    private final DirectoryService directoryService;

    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal UserPrincipal user, Model model) {
        List<Appointment> appointments = appointmentService.findForPatient(user.getId());
        model.addAttribute("appointments", appointments);
        model.addAttribute("waiting", appointments.stream().filter(a -> a.getStatus() == AppointmentStatus.PENDING).count());
        model.addAttribute("completed", appointments.stream().filter(Appointment::isCompleted).count());
        model.addAttribute("chart", MonthlyChart.of(appointments.stream()
                .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED).map(Appointment::getDateTime).toList()));
        return "patient/dashboard";
    }

    // ---------- Врачи ----------

    @GetMapping("/doctors")
    public String doctors(@RequestParam(required = false) String q,
                          @RequestParam(required = false) Long specialtyId,
                          @RequestParam(required = false) BigDecimal minRating,
                          @RequestParam(required = false) String sort,
                          Model model) {
        model.addAttribute("doctors", doctorService.search(q, specialtyId, minRating, sort));
        model.addAttribute("specialties", directoryService.findSpecialties());
        model.addAttribute("q", q);
        model.addAttribute("specialtyId", specialtyId);
        model.addAttribute("minRating", minRating);
        model.addAttribute("sort", sort);
        return "patient/doctors";
    }

    @GetMapping("/doctor/{id}")
    public String doctor(@PathVariable Long id, Model model) {
        model.addAttribute("doctor", doctorService.getAvailable(id));
        model.addAttribute("reviews", reviewService.findByDoctor(id));
        return "patient/doctor-profile";
    }

    // ---------- Запись ----------

    @GetMapping("/book-appointment/{doctorId}")
    public String bookingPage(@PathVariable Long doctorId, Model model) {
        model.addAttribute("doctor", doctorService.getAvailable(doctorId));
        model.addAttribute("slots", slotService.findFreeByDate(doctorId));
        return "patient/book-appointment";
    }

    @PostMapping("/book-appointment")
    public String book(@AuthenticationPrincipal UserPrincipal user, @RequestParam Long slotId, RedirectAttributes flash) {
        appointmentService.book(user.getId(), slotId);
        flash.addFlashAttribute("flashMessage", "Вы записаны. Врач должен подтвердить запись.");
        return "redirect:/patient/dashboard";
    }

    @GetMapping("/appointments/{id}/reschedule")
    public String reschedulePage(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id, Model model) {
        Appointment appointment = appointmentService.getForPatient(id, user.getId());
        model.addAttribute("appointment", appointment);
        model.addAttribute("doctor", appointment.getDoctor());
        model.addAttribute("slots", slotService.findFreeByDate(appointment.getDoctor().getId()));
        return "patient/book-appointment";
    }

    @PostMapping("/appointments/{id}/reschedule")
    public String reschedule(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                             @RequestParam Long slotId, RedirectAttributes flash) {
        appointmentService.reschedule(user.getId(), id, slotId);
        flash.addFlashAttribute("flashMessage", "Запись перенесена. Врач должен подтвердить новое время.");
        return "redirect:/patient/dashboard";
    }

    @PostMapping("/cancel-appointment/{id}")
    public String cancel(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id, RedirectAttributes flash) {
        appointmentService.cancelByPatient(user.getId(), id);
        flash.addFlashAttribute("flashMessage", "Запись отменена");
        return "redirect:/patient/dashboard";
    }

    // ---------- История ----------

    @GetMapping("/appointments/{id}")
    public String appointment(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id, Model model) {
        model.addAttribute("appointment", appointmentService.getForPatient(id, user.getId()));
        model.addAttribute("record", medicalRecordService.findRecord(id, user.getId()).orElse(null));
        model.addAttribute("prescriptions", medicalRecordService.findPrescriptions(id, user.getId()));
        model.addAttribute("review", reviewService.findByAppointment(id).orElse(null));
        return "patient/appointment";
    }

    @PostMapping("/appointments/{id}/review")
    public String review(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                         @Valid ReviewForm form, BindingResult errors, RedirectAttributes flash) {
        FormErrors.throwFirst(errors);
        reviewService.add(user.getId(), id, form);
        flash.addFlashAttribute("flashMessage", "Спасибо за отзыв");
        return "redirect:/patient/appointments/" + id;
    }

    @GetMapping("/prescriptions")
    public String prescriptions(@AuthenticationPrincipal UserPrincipal user, Model model) {
        model.addAttribute("prescriptions", medicalRecordService.findPrescriptionsOfPatient(user.getId()));
        model.addAttribute("diagnoses", medicalRecordService.findDiagnoses(user.getId()));
        return "patient/prescriptions";
    }
}
