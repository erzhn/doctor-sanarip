package com.telemedicine.system;

import com.telemedicine.system.dto.UserForm;
import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.Doctor;
import com.telemedicine.system.model.DoctorSlot;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.repository.DoctorRepository;
import com.telemedicine.system.repository.DoctorSlotRepository;
import com.telemedicine.system.repository.SpecialtyRepository;
import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.AppointmentService;
import com.telemedicine.system.service.UserService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;

/** Готовые данные для тестов. Логины уникальны, поэтому тесты не мешают друг другу. */
class Fixtures {

    static final String PASSWORD = "Password1";
    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired
    private UserService userService;
    @Autowired
    private DoctorRepository doctorRepository;
    @Autowired
    private DoctorSlotRepository slotRepository;
    @Autowired
    private SpecialtyRepository specialtyRepository;
    @Autowired
    private AppointmentService appointmentService;

    UserForm form(Role role) {
        int n = SEQUENCE.incrementAndGet();
        UserForm form = new UserForm();
        form.setUsername(role.name().toLowerCase() + n);
        form.setPassword(PASSWORD);
        form.setFullName(role.getTitle() + " Тестовый " + n);
        form.setRole(role);
        if (role == Role.DOCTOR) {
            form.setSpecialtyId(specialtyRepository.findAllByOrderByName().get(0).getId());
        }
        return form;
    }

    UserPrincipal user(Role role) {
        return new UserPrincipal(userService.create(form(role), true));
    }

    Doctor profileOf(UserPrincipal doctor) {
        return doctorRepository.findByUserId(doctor.getId()).orElseThrow();
    }

    DoctorSlot slot(UserPrincipal doctor, LocalDateTime start) {
        return slotRepository.save(new DoctorSlot(profileOf(doctor), start, start.plusMinutes(30)));
    }

    /** Слот через заданное число дней, в 10:00. */
    DoctorSlot slot(UserPrincipal doctor, int daysAhead) {
        return slot(doctor, LocalDate.now().plusDays(daysAhead).atTime(10, 0));
    }

    Appointment booked(UserPrincipal patient, UserPrincipal doctor) {
        return appointmentService.book(patient.getId(), slot(doctor, 3).getId());
    }

    /** Запись, которая начнётся через 10 минут: врач уже может начать консультацию. */
    Appointment bookedSoon(UserPrincipal patient, UserPrincipal doctor) {
        return appointmentService.book(patient.getId(), slot(doctor, LocalDateTime.now().plusMinutes(10)).getId());
    }

    Appointment inProgress(UserPrincipal patient, UserPrincipal doctor) {
        Appointment appointment = bookedSoon(patient, doctor);
        appointmentService.confirm(doctor.getId(), appointment.getId());
        appointmentService.start(doctor.getId(), appointment.getId());
        return appointment;
    }
}
