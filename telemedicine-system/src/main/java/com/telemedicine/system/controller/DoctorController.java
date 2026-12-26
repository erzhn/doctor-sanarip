package com.telemedicine.system.controller;

import com.telemedicine.system.dto.MedicalRecordForm;
import com.telemedicine.system.dto.PrescriptionForm;
import com.telemedicine.system.dto.SlotForm;
import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.AppointmentStatus;
import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.AppointmentService;
import com.telemedicine.system.service.DoctorService;
import com.telemedicine.system.service.MedicalRecordService;
import com.telemedicine.system.service.PharmacyService;
import com.telemedicine.system.service.SlotService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/doctor")
@RequiredArgsConstructor
public class DoctorController {

    private final AppointmentService appointmentService;
    private final DoctorService doctorService;
    private final SlotService slotService;
    private final MedicalRecordService medicalRecordService;
    private final PharmacyService pharmacyService;

    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal UserPrincipal user, Model model) {
        List<Appointment> appointments = appointmentService.findForDoctor(user.getId());
        model.addAttribute("doctor", doctorService.getByUserId(user.getId()));
        model.addAttribute("appointments", appointments);
        model.addAttribute("waiting", appointments.stream().filter(a -> a.getStatus() == AppointmentStatus.PENDING).count());
        model.addAttribute("confirmed", appointments.stream().filter(a -> a.getStatus() == AppointmentStatus.CONFIRMED).count());
        model.addAttribute("completed", appointments.stream().filter(Appointment::isCompleted).count());
        return "doctor/dashboard";
    }

    @PostMapping("/confirm-appointment/{id}")
    public String confirm(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id, RedirectAttributes flash) {
        appointmentService.confirm(user.getId(), id);
        flash.addFlashAttribute("flashMessage", "Запись подтверждена");
        return "redirect:/doctor/dashboard";
    }

    @PostMapping("/cancel-appointment/{id}")
    public String cancel(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id, RedirectAttributes flash) {
        appointmentService.cancelByDoctor(user.getId(), id);
        flash.addFlashAttribute("flashMessage", "Запись отменена, пациент получит уведомление");
        return "redirect:/doctor/dashboard";
    }

    // ---------- Расписание ----------

    @GetMapping("/slots")
    public String slots(@AuthenticationPrincipal UserPrincipal user, Model model) {
        model.addAttribute("schedule", slotService.findSchedule(user.getId()));
        model.addAttribute("tomorrow", LocalDate.now().plusDays(1));
        model.addAttribute("today", LocalDate.now());
        return "doctor/slots";
    }

    @PostMapping("/slots")
    public String publishSlots(@AuthenticationPrincipal UserPrincipal user,
                               @Valid SlotForm form, BindingResult errors, RedirectAttributes flash) {
        FormErrors.throwFirst(errors);
        int created = slotService.publish(user.getId(), form);
        flash.addFlashAttribute("flashMessage", "Добавлено слотов: " + created);
        return "redirect:/doctor/slots";
    }

    @PostMapping("/slots/{id}/delete")
    public String deleteSlot(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id, RedirectAttributes flash) {
        slotService.delete(user.getId(), id);
        flash.addFlashAttribute("flashMessage", "Слот удалён");
        return "redirect:/doctor/slots";
    }

    // ---------- Консультация ----------

    @GetMapping("/consultation/{id}")
    public String consultation(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id, Model model) {
        return consultationPage(user, id, model);
    }

    @PostMapping("/consultation/{id}/start")
    public String start(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        appointmentService.start(user.getId(), id);
        return "redirect:/doctor/consultation/" + id;
    }

    @PostMapping("/consultation/{id}/complete")
    public String complete(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id, RedirectAttributes flash) {
        appointmentService.complete(user.getId(), id);
        flash.addFlashAttribute("flashMessage", "Консультация завершена. Запись и рецепты можно дополнить.");
        return "redirect:/doctor/consultation/" + id;
    }

    @PostMapping("/consultation/{id}/record")
    public String saveRecord(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                             @Valid @ModelAttribute("recordForm") MedicalRecordForm form, BindingResult errors,
                             Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return consultationPage(user, id, model);
        }
        medicalRecordService.save(user.getId(), id, form);
        flash.addFlashAttribute("flashMessage", "Медицинская запись сохранена");
        return "redirect:/doctor/consultation/" + id;
    }

    @PostMapping("/consultation/{id}/prescriptions")
    public String addPrescription(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                                  @Valid PrescriptionForm form, BindingResult errors, RedirectAttributes flash) {
        FormErrors.throwFirst(errors);
        medicalRecordService.addPrescription(user.getId(), id, form);
        flash.addFlashAttribute("flashMessage", "Рецепт сохранён");
        return "redirect:/doctor/consultation/" + id;
    }

    @PostMapping("/consultation/{id}/prescriptions/{prescriptionId}/delete")
    public String deletePrescription(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                                     @PathVariable Long prescriptionId, RedirectAttributes flash) {
        medicalRecordService.deletePrescription(user.getId(), id, prescriptionId);
        flash.addFlashAttribute("flashMessage", "Рецепт удалён");
        return "redirect:/doctor/consultation/" + id;
    }

    private String consultationPage(UserPrincipal user, Long id, Model model) {
        Appointment appointment = appointmentService.getForDoctor(id, user.getId());
        LocalDateTime startAllowedFrom = appointmentService.startAllowedFrom(appointment);
        model.addAttribute("appointment", appointment);
        model.addAttribute("startAllowedFrom", startAllowedFrom);
        model.addAttribute("startAllowed", !LocalDateTime.now().isBefore(startAllowedFrom));
        if (!model.containsAttribute("recordForm")) {
            model.addAttribute("recordForm", medicalRecordService.findRecord(id, user.getId())
                    .map(MedicalRecordForm::new).orElseGet(MedicalRecordForm::new));
        }
        model.addAttribute("prescriptions", medicalRecordService.findPrescriptions(id, user.getId()));
        model.addAttribute("medicines", pharmacyService.findCatalog());
        return "doctor/consultation";
    }
}
