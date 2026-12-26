package com.telemedicine.system;

import com.telemedicine.system.dto.SlotForm;
import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.AppointmentStatus;
import com.telemedicine.system.model.DoctorSlot;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.repository.AppointmentRepository;
import com.telemedicine.system.repository.DoctorSlotRepository;
import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.AppointmentService;
import com.telemedicine.system.service.NotificationService;
import com.telemedicine.system.service.SlotService;
import com.telemedicine.system.service.UserService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingTest extends IntegrationTest {

    private static final int MAX_OPEN = 5;

    @Autowired
    private AppointmentService appointments;
    @Autowired
    private SlotService slots;
    @Autowired
    private UserService users;
    @Autowired
    private AppointmentRepository appointmentRepository;
    @Autowired
    private DoctorSlotRepository slotRepository;
    @Autowired
    private NotificationService notifications;
    @Autowired
    private JdbcTemplate jdbc;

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
        List<Runnable> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            UserPrincipal rival = given.user(Role.PATIENT);
            attempts.add(() -> appointments.book(rival.getId(), slot.getId()));
        }
        assertThat(Parallel.countSuccessful(attempts)).isEqualTo(1);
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
    void partlyOverlappingVisitsAreRejectedAndAdjacentAreNot() {
        LocalDateTime noon = LocalDate.now().plusDays(2).atTime(12, 0);
        appointments.book(patient.getId(), given.slot(doctor, noon).getId());
        UserPrincipal other = given.user(Role.DOCTOR);
        DoctorSlot overlapping = given.slot(other, noon.plusMinutes(15));
        DoctorSlot adjacent = given.slot(given.user(Role.DOCTOR), noon.plusMinutes(30));

        assertThatThrownBy(() -> appointments.book(patient.getId(), overlapping.getId()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("пересекается");
        assertThat(appointments.book(patient.getId(), adjacent.getId()).getStatus()).isEqualTo(AppointmentStatus.PENDING);
    }

    @Test
    void patientCannotOverlapHimselfWithSimultaneousRequests() throws Exception {
        LocalDateTime noon = LocalDate.now().plusDays(2).atTime(12, 0);
        List<Runnable> attempts = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            DoctorSlot slot = given.slot(given.user(Role.DOCTOR), noon.plusMinutes(i));
            attempts.add(() -> appointments.book(patient.getId(), slot.getId()));
        }
        assertThat(Parallel.countSuccessful(attempts)).isEqualTo(1);
    }

    @Test
    void patientCannotTakeWholeSchedule() {
        List<Appointment> open = new ArrayList<>();
        for (int day = 1; day <= MAX_OPEN; day++) {
            open.add(appointments.book(patient.getId(), given.slot(doctor, day).getId()));
        }
        Long extra = given.slot(doctor, MAX_OPEN + 1).getId();
        assertThatThrownBy(() -> appointments.book(patient.getId(), extra))
                .isInstanceOf(BusinessException.class).hasMessageContaining("не больше " + MAX_OPEN);
        appointments.reschedule(patient.getId(), open.get(4).getId(), extra);

        // Место освобождает и отмена, и приём, время которого прошло: иначе неявка врача мешала бы записаться
        appointments.cancelByPatient(patient.getId(), open.get(4).getId());
        appointments.book(patient.getId(), given.slot(doctor, MAX_OPEN + 2).getId());
        moveToPast(open.get(0));
        appointments.book(patient.getId(), given.slot(doctor, MAX_OPEN + 3).getId());
    }

    @Test
    void simultaneousRequestsCannotExceedLimit() throws Exception {
        List<Runnable> attempts = new ArrayList<>();
        for (int day = 1; day <= MAX_OPEN + 3; day++) {
            Long slotId = given.slot(doctor, day).getId();
            attempts.add(() -> appointments.book(patient.getId(), slotId));
        }
        assertThat(Parallel.countSuccessful(attempts)).isEqualTo(MAX_OPEN);
    }

    @Test
    void visitCanBeMovedToTimeOverlappingItsOldTime() {
        LocalDateTime noon = LocalDate.now().plusDays(2).atTime(12, 0);
        Appointment appointment = appointments.book(patient.getId(), given.slot(doctor, noon).getId());
        appointments.reschedule(patient.getId(), appointment.getId(), given.slot(doctor, noon.plusMinutes(15)).getId());
        assertThat(appointments.getForPatient(appointment.getId(), patient.getId()).getDateTime()).isEqualTo(noon.plusMinutes(15));
    }

    @Test
    void visitCannotBeConfirmedAfterItsTime() {
        Appointment appointment = given.booked(patient, doctor);
        moveToPast(appointment);
        assertThatThrownBy(() -> appointments.confirm(doctor.getId(), appointment.getId()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("уже прошло");
    }

    @Test
    void unconfirmedVisitIsClosedAfterItsTime() {
        Appointment forgotten = given.booked(patient, doctor);
        Appointment confirmed = appointments.book(patient.getId(), given.slot(doctor, 4).getId());
        appointments.confirm(doctor.getId(), confirmed.getId());
        Appointment upcoming = appointments.book(patient.getId(), given.slot(doctor, 5).getId());
        moveToPast(forgotten);
        moveToPast(confirmed);

        appointments.cancelExpired();

        assertThat(statusOf(forgotten)).isEqualTo(AppointmentStatus.CANCELLED);
        assertThat(statusOf(confirmed)).isEqualTo(AppointmentStatus.CONFIRMED);
        assertThat(statusOf(upcoming)).isEqualTo(AppointmentStatus.PENDING);
        assertThat(notifications.findLatest(patient.getId()).get(0).getTitle()).contains("не подтвердил");
    }

    @Test
    void blockingDoctorCancelsUpcomingVisitsAndTellsPatients() {
        Appointment pending = given.booked(patient, doctor);
        Appointment confirmed = appointments.book(patient.getId(), given.slot(doctor, 4).getId());
        appointments.confirm(doctor.getId(), confirmed.getId());
        Appointment finished = given.inProgress(given.user(Role.PATIENT), doctor);
        appointments.complete(doctor.getId(), finished.getId());
        long before = notifications.countUnread(patient.getId());

        assertThat(users.setEnabled(given.user(Role.ADMIN).getId(), doctor.getId(), false)).isEqualTo(2);

        assertThat(statusOf(pending)).isEqualTo(AppointmentStatus.CANCELLED);
        assertThat(statusOf(confirmed)).isEqualTo(AppointmentStatus.CANCELLED);
        assertThat(appointmentRepository.findById(finished.getId()).orElseThrow().getStatus()).isEqualTo(AppointmentStatus.COMPLETED);
        assertThat(notifications.countUnread(patient.getId())).isEqualTo(before + 2);
    }

    @Test
    void visitCannotBeMovedWhileDoctorIsUnderReview() {
        Appointment appointment = given.booked(patient, doctor);
        DoctorSlot later = given.slot(doctor, 5);
        jdbc.update("update doctors set approved = false where user_id = ?", doctor.getId());

        assertThatThrownBy(() -> appointments.reschedule(patient.getId(), appointment.getId(), later.getId()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("не принимает новые записи");
        assertThat(statusOf(appointment)).isEqualTo(AppointmentStatus.PENDING);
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
    void simultaneousPublishingNeverOverlaps() throws Exception {
        List<Runnable> attempts = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            SlotForm form = new SlotForm();
            form.setDate(LocalDate.now().plusDays(1));
            form.setFrom(LocalTime.of(9, i * 5));
            form.setTo(LocalTime.of(12, 0));
            form.setDays(14);
            attempts.add(() -> slots.publish(doctor.getId(), form));
        }
        Parallel.countSuccessful(attempts);

        List<DoctorSlot> created = slotRepository.findByDoctorIdAndStartTimeAfterOrderByStartTime(
                given.profileOf(doctor).getId(), LocalDateTime.now());
        assertThat(created).isNotEmpty();
        for (int i = 1; i < created.size(); i++) {
            assertThat(created.get(i).getStartTime()).isAfterOrEqualTo(created.get(i - 1).getEndTime());
        }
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

    private AppointmentStatus statusOf(Appointment appointment) {
        return appointments.getForPatient(appointment.getId(), patient.getId()).getStatus();
    }

    private void moveToPast(Appointment appointment) {
        jdbc.update("update appointments set date_time = ? where id = ?", LocalDateTime.now().minusHours(1), appointment.getId());
    }
}
