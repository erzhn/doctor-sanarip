package com.telemedicine.system.service;

import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.AppointmentStatus;
import com.telemedicine.system.repository.AppointmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;

    public AppointmentService(AppointmentRepository appointmentRepository) {
        this.appointmentRepository = appointmentRepository;
    }

    public Appointment createAppointment(Appointment appointment) {
        return appointmentRepository.save(appointment);
    }

    public List<Appointment> findByPatientId(Long patientId) {
        return appointmentRepository.findByPatientIdOrderByDateTimeDesc(patientId);
    }

    public List<Appointment> findByDoctorId(Long doctorId) {
        return appointmentRepository.findByDoctorIdOrderByDateTimeDesc(doctorId);
    }

    public Optional<Appointment> findById(Long id) {
        return appointmentRepository.findById(id);
    }

    /**
     * Универсальное обновление статуса (для контроллера пациента и т.п.)
     */
    @Transactional
    public void updateStatus(Long appointmentId, AppointmentStatus status) {
        Appointment a = appointmentRepository.findById(appointmentId).orElseThrow();
        a.setStatus(status);
        // save не обязателен из-за @Transactional, но пусть будет явно:
        appointmentRepository.save(a);
    }

    // Пациент может отменить ТОЛЬКО свою запись
    public boolean cancelAsPatient(Long appointmentId, Long patientId) {
        if (!appointmentRepository.existsByIdAndPatientId(appointmentId, patientId)) {
            return false;
        }
        return appointmentRepository.findById(appointmentId).map(a -> {
            if (a.getStatus() == AppointmentStatus.CANCELLED || a.getStatus() == AppointmentStatus.COMPLETED) {
                return false;
            }
            a.setStatus(AppointmentStatus.CANCELLED);
            appointmentRepository.save(a);
            return true;
        }).orElse(false);
    }

    // Врач может подтвердить ТОЛЬКО свою запись
    public boolean confirmAsDoctor(Long appointmentId, Long doctorId) {
        if (!appointmentRepository.existsByIdAndDoctorId(appointmentId, doctorId)) {
            return false;
        }
        return appointmentRepository.findById(appointmentId).map(a -> {
            if (a.getStatus() != AppointmentStatus.PENDING) {
                return false;
            }
            a.setStatus(AppointmentStatus.CONFIRMED);
            appointmentRepository.save(a);
            return true;
        }).orElse(false);
    }

    // Врач может завершить ТОЛЬКО свою запись
    public boolean completeAsDoctor(Long appointmentId, Long doctorId) {
        if (!appointmentRepository.existsByIdAndDoctorId(appointmentId, doctorId)) {
            return false;
        }
        return appointmentRepository.findById(appointmentId).map(a -> {
            if (a.getStatus() != AppointmentStatus.CONFIRMED) {
                return false;
            }
            a.setStatus(AppointmentStatus.COMPLETED);
            appointmentRepository.save(a);
            return true;
        }).orElse(false);
    }
}
