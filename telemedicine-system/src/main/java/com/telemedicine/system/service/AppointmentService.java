package com.telemedicine.system.service;

import com.telemedicine.system.config.AppProperties;
import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.AppointmentStatus;
import com.telemedicine.system.model.DoctorSlot;
import com.telemedicine.system.model.User;
import com.telemedicine.system.repository.AppointmentRepository;
import com.telemedicine.system.repository.DoctorSlotRepository;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    private static final List<AppointmentStatus> ACTIVE =
            List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED, AppointmentStatus.IN_PROGRESS);
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final AppointmentRepository appointmentRepository;
    private final DoctorSlotRepository slotRepository;
    private final DoctorService doctorService;
    private final UserService userService;
    private final NotificationService notificationService;
    private final AppProperties properties;

    // ---------- Просмотр ----------

    @Transactional(readOnly = true)
    public List<Appointment> findForPatient(Long patientId) {
        return appointmentRepository.findByPatientIdOrderByDateTimeDesc(patientId);
    }

    @Transactional(readOnly = true)
    public List<Appointment> findForDoctor(Long doctorUserId) {
        return appointmentRepository.findByDoctorUserIdOrderByDateTimeDesc(doctorUserId);
    }

    @Transactional(readOnly = true)
    public List<Appointment> findLatest(int limit) {
        return appointmentRepository.findAllByOrderByDateTimeDesc(PageRequest.of(0, limit));
    }

    @Transactional(readOnly = true)
    public Appointment getForParticipant(Long appointmentId, Long userId) {
        return appointmentRepository.findForParticipant(appointmentId, userId).orElseThrow(AppointmentService::notFound);
    }

    @Transactional(readOnly = true)
    public Appointment getForPatient(Long appointmentId, Long patientId) {
        return appointmentRepository.findByIdAndPatientId(appointmentId, patientId).orElseThrow(AppointmentService::notFound);
    }

    @Transactional(readOnly = true)
    public Appointment getForDoctor(Long appointmentId, Long doctorUserId) {
        return appointmentRepository.findByIdAndDoctorUserId(appointmentId, doctorUserId).orElseThrow(AppointmentService::notFound);
    }

    // ---------- Действия пациента ----------

    @Transactional
    public Appointment book(Long patientId, Long slotId) {
        DoctorSlot slot = lockFreeSlot(slotId, patientId);
        User patient = userService.getById(patientId);

        Appointment appointment = new Appointment();
        appointment.setPatient(patient);
        appointment.setDoctor(slot.getDoctor());
        assignSlot(appointment, slot);
        saveWithFreeSlot(appointment);

        notificationService.send(slot.getDoctor().getUser(), "Новая запись",
                patient.getFullName() + ", " + WHEN.format(slot.getStartTime()), "/doctor/dashboard");
        return appointment;
    }

    @Transactional
    public void reschedule(Long patientId, Long appointmentId, Long newSlotId) {
        Appointment appointment = getForPatient(appointmentId, patientId);
        requireChangeAllowed(appointment);
        DoctorSlot slot = lockFreeSlot(newSlotId, patientId);
        if (!slot.getDoctor().getId().equals(appointment.getDoctor().getId())) {
            throw new BusinessException("Перенести запись можно только к тому же врачу");
        }
        String before = WHEN.format(appointment.getDateTime());
        assignSlot(appointment, slot);
        appointment.setStatus(AppointmentStatus.PENDING);
        saveWithFreeSlot(appointment);

        notificationService.send(appointment.getDoctor().getUser(), "Запись перенесена",
                "%s: с %s на %s".formatted(appointment.getPatient().getFullName(), before, WHEN.format(slot.getStartTime())),
                "/doctor/dashboard");
    }

    @Transactional
    public void cancelByPatient(Long patientId, Long appointmentId) {
        Appointment appointment = getForPatient(appointmentId, patientId);
        requireChangeAllowed(appointment);
        appointment.setStatus(AppointmentStatus.CANCELLED);
        notificationService.send(appointment.getDoctor().getUser(), "Пациент отменил запись",
                appointment.getPatient().getFullName() + ", " + WHEN.format(appointment.getDateTime()), "/doctor/dashboard");
    }

    // ---------- Действия врача ----------

    @Transactional
    public void confirm(Long doctorUserId, Long appointmentId) {
        Appointment appointment = getForDoctor(appointmentId, doctorUserId);
        requireStatus(appointment, AppointmentStatus.PENDING);
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        notifyPatient(appointment, "Врач подтвердил запись");
    }

    @Transactional
    public void cancelByDoctor(Long doctorUserId, Long appointmentId) {
        Appointment appointment = getForDoctor(appointmentId, doctorUserId);
        if (!appointment.isOpen()) {
            throw wrongStatus(appointment);
        }
        appointment.setStatus(AppointmentStatus.CANCELLED);
        notifyPatient(appointment, "Врач отменил запись");
    }

    @Transactional
    public void start(Long doctorUserId, Long appointmentId) {
        Appointment appointment = getForDoctor(appointmentId, doctorUserId);
        requireStatus(appointment, AppointmentStatus.CONFIRMED);
        appointment.setStatus(AppointmentStatus.IN_PROGRESS);
        appointment.setStartedAt(LocalDateTime.now());
        notifyPatient(appointment, "Консультация началась");
    }

    @Transactional
    public void complete(Long doctorUserId, Long appointmentId) {
        Appointment appointment = getForDoctor(appointmentId, doctorUserId);
        requireStatus(appointment, AppointmentStatus.IN_PROGRESS);
        appointment.setStatus(AppointmentStatus.COMPLETED);
        appointment.setFinishedAt(LocalDateTime.now());
        notifyPatient(appointment, "Консультация завершена, можно оставить отзыв");
    }

    // ---------- Правила ----------

    private DoctorSlot lockFreeSlot(Long slotId, Long patientId) {
        DoctorSlot slot = slotRepository.findByIdForUpdate(slotId)
                .orElseThrow(() -> new NotFoundException("Это время больше недоступно"));
        doctorService.getAvailable(slot.getDoctor().getId());
        if (!slot.getStartTime().isAfter(LocalDateTime.now())) {
            throw new BusinessException("Это время уже прошло, выберите другое");
        }
        if (appointmentRepository.existsBySlotIdAndStatusNot(slotId, AppointmentStatus.CANCELLED)) {
            throw slotTaken();
        }
        if (appointmentRepository.existsByPatientIdAndDateTimeAndStatusIn(patientId, slot.getStartTime(), ACTIVE)) {
            throw new BusinessException("У вас уже есть запись на это время");
        }
        return slot;
    }

    private void saveWithFreeSlot(Appointment appointment) {
        try {
            appointmentRepository.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException e) {
            throw slotTaken();
        }
    }

    private void requireChangeAllowed(Appointment appointment) {
        if (!appointment.isOpen()) {
            throw wrongStatus(appointment);
        }
        int hours = properties.booking().minHoursBeforeChange();
        if (LocalDateTime.now().plusHours(hours).isAfter(appointment.getDateTime())) {
            throw new BusinessException("Изменить запись можно не позднее чем за %d ч до приёма".formatted(hours));
        }
    }

    private void notifyPatient(Appointment appointment, String title) {
        notificationService.send(appointment.getPatient(), title,
                appointment.getDoctor().getUser().getFullName() + ", " + WHEN.format(appointment.getDateTime()),
                "/patient/appointments/" + appointment.getId());
    }

    private static void assignSlot(Appointment appointment, DoctorSlot slot) {
        appointment.setSlot(slot);
        appointment.setDateTime(slot.getStartTime());
    }

    private static void requireStatus(Appointment appointment, AppointmentStatus expected) {
        if (appointment.getStatus() != expected) {
            throw wrongStatus(appointment);
        }
    }

    private static BusinessException wrongStatus(Appointment appointment) {
        return new BusinessException("Действие недоступно: статус записи «%s»".formatted(appointment.getStatus().getTitle()));
    }

    private static BusinessException slotTaken() {
        return new BusinessException("Это время только что заняли, выберите другое");
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Запись не найдена");
    }
}
