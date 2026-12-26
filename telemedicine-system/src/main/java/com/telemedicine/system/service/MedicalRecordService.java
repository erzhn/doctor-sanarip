package com.telemedicine.system.service;

import com.telemedicine.system.config.AppProperties;
import com.telemedicine.system.dto.MedicalRecordForm;
import com.telemedicine.system.dto.PrescriptionForm;
import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.MedicalRecord;
import com.telemedicine.system.model.Medicine;
import com.telemedicine.system.model.Prescription;
import com.telemedicine.system.repository.MedicalRecordRepository;
import com.telemedicine.system.repository.MedicineRepository;
import com.telemedicine.system.repository.PrescriptionRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Медицинские записи и рецепты: пишет врач, ведущий приём, читают только участники приёма. */
@Service
@RequiredArgsConstructor
public class MedicalRecordService {

    private final MedicalRecordRepository recordRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicineRepository medicineRepository;
    private final AppointmentService appointmentService;
    private final NotificationService notificationService;
    private final AppProperties properties;

    @Transactional(readOnly = true)
    public Optional<MedicalRecord> findRecord(Long appointmentId, Long userId) {
        appointmentService.getForParticipant(appointmentId, userId);
        return recordRepository.findByAppointmentId(appointmentId);
    }

    @Transactional(readOnly = true)
    public List<Prescription> findPrescriptions(Long appointmentId, Long userId) {
        appointmentService.getForParticipant(appointmentId, userId);
        return prescriptionRepository.findByAppointmentIdOrderById(appointmentId);
    }

    @Transactional(readOnly = true)
    public List<Prescription> findPrescriptionsOfPatient(Long patientId) {
        return prescriptionRepository.findByAppointmentPatientIdOrderByCreatedAtDesc(patientId);
    }

    /** Диагнозы пациента по номерам приёмов. */
    @Transactional(readOnly = true)
    public Map<Long, String> findDiagnoses(Long patientId) {
        return recordRepository.findByAppointmentPatientIdOrderByCreatedAtDesc(patientId).stream()
                .collect(Collectors.toMap(r -> r.getAppointment().getId(), MedicalRecord::getDiagnosis));
    }

    @Transactional
    public void save(Long doctorUserId, Long appointmentId, MedicalRecordForm form) {
        Appointment appointment = getRecordable(doctorUserId, appointmentId);
        MedicalRecord record = recordRepository.findByAppointmentId(appointmentId).orElseGet(MedicalRecord::new);
        boolean created = record.getId() == null;
        record.setAppointment(appointment);
        record.setDiagnosis(form.getDiagnosis().trim());
        record.setNotes(form.getNotes());
        record.setRecommendations(form.getRecommendations());
        recordRepository.save(record);
        if (created) {
            notifyPatient(appointment, "Врач заполнил медицинскую запись");
        }
    }

    @Transactional
    public void addPrescription(Long doctorUserId, Long appointmentId, PrescriptionForm form) {
        Appointment appointment = getRecordable(doctorUserId, appointmentId);
        Prescription prescription = new Prescription();
        prescription.setAppointment(appointment);
        prescription.setMedicine(medicineRepository.findById(form.getMedicineId())
                .filter(Medicine::isActive)
                .orElseThrow(() -> new BusinessException("Выберите лекарство из списка")));
        prescription.setQuantity(form.getQuantity());
        prescription.setValidUntil(LocalDate.now().plusDays(properties.pharmacy().prescriptionValidDays()));
        prescription.setDosage(form.getDosage().trim());
        prescription.setInstructions(form.getInstructions());
        prescriptionRepository.save(prescription);
        notifyPatient(appointment, "Врач выписал рецепт");
    }

    @Transactional
    public void deletePrescription(Long doctorUserId, Long appointmentId, Long prescriptionId) {
        getRecordable(doctorUserId, appointmentId);
        Prescription prescription = prescriptionRepository.findByIdAndAppointmentId(prescriptionId, appointmentId)
                .orElseThrow(() -> new NotFoundException("Рецепт не найден"));
        if (prescription.isOrdered()) {
            throw new BusinessException("По этому рецепту уже заказали лекарство, удалить его нельзя");
        }
        prescriptionRepository.delete(prescription);
    }

    private Appointment getRecordable(Long doctorUserId, Long appointmentId) {
        Appointment appointment = appointmentService.getForDoctor(appointmentId, doctorUserId);
        if (!appointment.isRecordable()) {
            throw new BusinessException("Сначала начните консультацию");
        }
        return appointment;
    }

    private void notifyPatient(Appointment appointment, String title) {
        notificationService.send(appointment.getPatient(), title,
                appointment.getDoctor().getUser().getFullName(), "/patient/appointments/" + appointment.getId());
    }
}
