package com.telemedicine.system.controller.api;

import com.telemedicine.system.dto.ApiModels.AppointmentResponse;
import com.telemedicine.system.dto.ApiModels.BookingRequest;
import com.telemedicine.system.dto.ApiModels.MedicalRecordResponse;
import com.telemedicine.system.dto.ApiModels.PrescriptionResponse;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.AppointmentService;
import com.telemedicine.system.service.MedicalRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Записи и рецепты")
public class AppointmentApiController {

    private final AppointmentService appointmentService;
    private final MedicalRecordService medicalRecordService;

    @GetMapping("/appointments")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    @Operation(summary = "Свои записи: пациента или врача")
    public List<AppointmentResponse> list(@AuthenticationPrincipal UserPrincipal user) {
        List<Appointment> appointments = user.getRole() == Role.DOCTOR
                ? appointmentService.findForDoctor(user.getId())
                : appointmentService.findForPatient(user.getId());
        return appointments.stream().map(AppointmentResponse::of).toList();
    }

    @PostMapping("/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('PATIENT')")
    @Operation(summary = "Записаться на свободное время")
    public AppointmentResponse book(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody BookingRequest request) {
        Long id = appointmentService.book(user.getId(), request.slotId()).getId();
        return AppointmentResponse.of(appointmentService.getForPatient(id, user.getId()));
    }

    @PostMapping("/appointments/{id}/cancel")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    @Operation(summary = "Отменить свою запись")
    public AppointmentResponse cancel(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        if (user.getRole() == Role.DOCTOR) {
            appointmentService.cancelByDoctor(user.getId(), id);
        } else {
            appointmentService.cancelByPatient(user.getId(), id);
        }
        return AppointmentResponse.of(appointmentService.getForParticipant(id, user.getId()));
    }

    @PostMapping("/appointments/{id}/confirm")
    @PreAuthorize("hasRole('DOCTOR')")
    @Operation(summary = "Подтвердить запись (врач)")
    public AppointmentResponse confirm(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        appointmentService.confirm(user.getId(), id);
        return AppointmentResponse.of(appointmentService.getForDoctor(id, user.getId()));
    }

    @GetMapping("/appointments/{id}/record")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    @Operation(summary = "Медицинская запись приёма")
    public MedicalRecordResponse record(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        return medicalRecordService.findRecord(id, user.getId()).map(MedicalRecordResponse::of)
                .orElseThrow(() -> new NotFoundException("Врач ещё не заполнил медицинскую запись"));
    }

    @GetMapping("/prescriptions")
    @PreAuthorize("hasRole('PATIENT')")
    @Operation(summary = "Свои рецепты")
    public List<PrescriptionResponse> prescriptions(@AuthenticationPrincipal UserPrincipal user) {
        return medicalRecordService.findPrescriptionsOfPatient(user.getId()).stream().map(PrescriptionResponse::of).toList();
    }
}
