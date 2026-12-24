package com.telemedicine.system.service;

import com.telemedicine.system.model.MedicalRecord;
import com.telemedicine.system.repository.MedicalRecordRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class MedicalRecordService {

    private final MedicalRecordRepository medicalRecordRepository;

    public MedicalRecordService(MedicalRecordRepository medicalRecordRepository) {
        this.medicalRecordRepository = medicalRecordRepository;
    }

    public MedicalRecord createRecord(MedicalRecord record) {
        return medicalRecordRepository.save(record);
    }

    public Optional<MedicalRecord> findByAppointmentId(Long appointmentId) {
        return medicalRecordRepository.findByAppointmentId(appointmentId);
    }

    public Optional<MedicalRecord> findByAppointmentIdForPatient(Long appointmentId, Long patientId) {
        return medicalRecordRepository.findByAppointmentIdAndAppointmentPatientId(appointmentId, patientId);
    }
}
