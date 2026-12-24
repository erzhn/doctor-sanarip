package com.telemedicine.system;

import com.telemedicine.system.dto.SlotForm;
import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.AppointmentStatus;
import com.telemedicine.system.model.DoctorSlot;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.repository.AppointmentRepository;
import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.AppointmentService;
import com.telemedicine.system.service.SlotService;
import com.telemedicine.system.service.UserService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingTest extends IntegrationTest {

    @Autowired
    private AppointmentService appointments;
    @Autowired
    private SlotService slots;
    @Autowired
    private UserService users;
    @Autowired
    private AppointmentRepository appointmentRepository;

    private UserPrincipal doctor;
    private UserPrincipal patient;

    @BeforeEach
    void setUp() {
        doctor = given.user(Role.DOCTOR);
        patient = given.user(Role.PATIENT);
    }

    @Test
    void bookedSlotIsNoLongerFree() {
        DoctorSlot slot = given.slot(doctor, 1);
        appointments.book(patient.getId(), slot.getId());

        assertThat(slots.findFreeByDate(given.profileOf(doctor).getId())).isEmpty();
        UserPrincipal other = given.user(Role.PATIENT);
        assertThatThrownBy(() -> appointments.book(other.getId(), slot.getId()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("только что заняли");
    }

    @Test
    void onlyOneOfManySimultaneousBookingsWins() throws Exception {
        DoctorSlot slot = given.slot(doctor, 1);
        List<Callable<Boolean>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            UserPrincipal rival = given.user(Role.PATIENT);
            attempts.add(() -> {
                try {
                    appointments.book(rival.getId(), slot.getId());
                    return true;
                } catch (BusinessException e) {
                    return false;
                }
            });
        }
        ExecutorService pool = Executors.newFixedThreadPool(attempts.size());
        try {
            int won = 0;
            for (Future<Boolean> result : pool.invokeAll(attempts, 20, TimeUnit.SECONDS)) {
                won += result.get() ? 1 : 0;
            }
            assertThat(won).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void databaseItselfRejectsSecondActiveAppointmentForSlot() {
        Appointment first = given.booked(patient, doctor);
        Appointment duplicate = new Appointment();
        duplicate.setPatient(users.getById(given.user(Role.PATIENT).getId()));
        duplicate.setDoctor(given.profileOf(doctor));
        duplicate.setSlot(first.getSlot());
        duplicate.setDateTime(first.getDateTime());

        assertThatThrownBy(() -> appointmentRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void cancelledSlotCanBeBookedAgain() {
        Appointment appointment = given.booked(patient, doctor);
        appointments.cancelByPatient(patient.getId(), appointment.getId());

        UserPrincipal next = given.user(Role.PATIENT);
        assertThat(appointments.book(next.getId(), appointment.getSlot().getId()).getStatus())
                .isEqualTo(AppointmentStatus.PENDING);
    }

    @Test
    void pastSlotCannotBeBooked() {
        DoctorSlot slot = given.slot(doctor, LocalDateTime.now().minusHours(1));
        assertThatThrownBy(() -> appointments.book(patient.getId(), slot.getId()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("уже прошло");
    }

    @Test
    void patientCannotBeInTwoPlacesAtOnce() {
        LocalDateTime time = LocalDate.now().plusDays(2).atTime(12, 0);
        appointments.book(patient.getId(), given.slot(doctor, time).getId());
        DoctorSlot sameTime = given.slot(given.user(Role.DOCTOR), time);

        assertThatThrownBy(() -> appointments.book(patient.getId(), sameTime.getId()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("уже есть запись");
    }

    @Test
    void unapprovedDoctorIsNotAvailable() {
        UserPrincipal newcomer = new UserPrincipal(users.create(given.form(Role.DOCTOR), false));
        DoctorSlot slot = given.slot(newcomer, 1);
        assertThatThrownBy(() -> appointments.book(patient.getId(), slot.getId())).isInstanceOf(NotFoundException.class);
    }

    @Test
    void lateCancellationIsRejectedForPatientButAllowedForDoctor() {
        DoctorSlot soon = given.slot(doctor, LocalDateTime.now().plusMinutes(90));
        Appointment appointment = appointments.book(patient.getId(), soon.getId());

        assertThatThrownBy(() -> appointments.cancelByPatient(patient.getId(), appointment.getId()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("не позднее чем за 2 ч");
        appointments.cancelByDoctor(doctor.getId(), appointment.getId());
        assertThat(appointments.getForPatient(appointment.getId(), patient.getId()).getStatus())
                .isEqualTo(AppointmentStatus.CANCELLED);
    }

    @Test
    void rescheduleFreesOldSlotAndNeedsNewConfirmation() {
        Appointment appointment = given.booked(patient, doctor);
        appointments.confirm(doctor.getId(), appointment.getId());
        DoctorSlot later = given.slot(doctor, 5);

        appointments.reschedule(patient.getId(), appointment.getId(), later.getId());

        Appointment moved = appointments.getForPatient(appointment.getId(), patient.getId());
        assertThat(moved.getStatus()).isEqualTo(AppointmentStatus.PENDING);
        assertThat(moved.getDateTime()).isEqualTo(later.getStartTime());
        assertThat(slots.findFreeByDate(given.profileOf(doctor).getId()).values().stream().flatMap(List::stream))
                .extracting(DoctorSlot::getId).containsExactly(appointment.getSlot().getId());
    }

    @Test
    void rescheduleToAnotherDoctorIsRejected() {
        Appointment appointment = given.booked(patient, doctor);
        DoctorSlot foreign = given.slot(given.user(Role.DOCTOR), 5);
        assertThatThrownBy(() -> appointments.reschedule(patient.getId(), appointment.getId(), foreign.getId()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("к тому же врачу");
    }

    @Test
    void publishingSkipsOverlappingSlots() {
        SlotForm form = new SlotForm();
        form.setDate(LocalDate.now().plusDays(1));
        form.setFrom(LocalTime.of(9, 0));
        form.setTo(LocalTime.of(11, 0));
        form.setDays(2);
        assertThat(slots.publish(doctor.getId(), form)).isEqualTo(8);

        form.setFrom(LocalTime.of(10, 45));
        form.setTo(LocalTime.of(12, 15));
        form.setDays(1);
        assertThat(slots.publish(doctor.getId(), form)).as("10:45 пересекается с 10:30, остаются 11:15 и 11:45").isEqualTo(2);
    }

    @Test
    void busySlotCannotBeDeletedAndFreeOneCan() {
        Appointment appointment = given.booked(patient, doctor);
        Long slotId = appointment.getSlot().getId();
        assertThatThrownBy(() -> slots.delete(doctor.getId(), slotId)).isInstanceOf(BusinessException.class);

        appointments.cancelByDoctor(doctor.getId(), appointment.getId());
        slots.delete(doctor.getId(), slotId);
        assertThat(appointments.getForPatient(appointment.getId(), patient.getId()).getSlot()).isNull();
    }
}
