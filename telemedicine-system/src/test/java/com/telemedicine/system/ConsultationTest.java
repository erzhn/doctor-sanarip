package com.telemedicine.system;

import com.telemedicine.system.dto.ChatMessageDto;
import com.telemedicine.system.dto.MedicalRecordForm;
import com.telemedicine.system.dto.PrescriptionForm;
import com.telemedicine.system.dto.ReviewForm;
import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.AppointmentStatus;
import com.telemedicine.system.model.Doctor;
import com.telemedicine.system.model.Medicine;
import com.telemedicine.system.model.MedicineOrder;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.repository.MedicineRepository;
import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.AppointmentService;
import com.telemedicine.system.service.ChatService;
import com.telemedicine.system.service.MedicalRecordService;
import com.telemedicine.system.service.NotificationService;
import com.telemedicine.system.service.PharmacyService;
import com.telemedicine.system.service.ReviewService;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConsultationTest extends IntegrationTest {

    @Autowired
    private AppointmentService appointments;
    @Autowired
    private MedicalRecordService records;
    @Autowired
    private ReviewService reviews;
    @Autowired
    private PharmacyService pharmacy;
    @Autowired
    private NotificationService notifications;
    @Autowired
    private ChatService chat;
    @Autowired
    private MedicineRepository medicines;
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
    void medicalTextIsEncryptedInDatabase() {
        Appointment visit = given.inProgress(patient, doctor);
        records.save(doctor.getId(), visit.getId(), record("Острый бронхит"));

        String stored = jdbc.queryForObject(
                "select diagnosis from medical_records where appointment_id = ?", String.class, visit.getId());
        assertThat(stored).startsWith("v1:").doesNotContain("бронхит");
        assertThat(records.findRecord(visit.getId(), patient.getId()).orElseThrow().getDiagnosis())
                .isEqualTo("Острый бронхит");
    }

    @Test
    void outsidersCannotReadOrWriteRecord() {
        Appointment visit = given.inProgress(patient, doctor);
        records.save(doctor.getId(), visit.getId(), record("Мигрень"));

        Long otherPatient = given.user(Role.PATIENT).getId();
        Long otherDoctor = given.user(Role.DOCTOR).getId();
        assertThatThrownBy(() -> records.findRecord(visit.getId(), otherPatient)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> records.findPrescriptions(visit.getId(), otherDoctor)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> records.save(otherDoctor, visit.getId(), record("Другое"))).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> records.save(patient.getId(), visit.getId(), record("Другое"))).isInstanceOf(NotFoundException.class);
    }

    @Test
    void recordNeedsStartedConsultation() {
        Appointment visit = given.booked(patient, doctor);
        assertThatThrownBy(() -> records.save(doctor.getId(), visit.getId(), record("Рано")))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void statusesFollowTheOrder() {
        Appointment visit = given.booked(patient, doctor);
        assertThatThrownBy(() -> appointments.start(doctor.getId(), visit.getId())).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> appointments.complete(doctor.getId(), visit.getId())).isInstanceOf(BusinessException.class);
        appointments.confirm(doctor.getId(), visit.getId());
        appointments.start(doctor.getId(), visit.getId());
        assertThatThrownBy(() -> appointments.cancelByPatient(patient.getId(), visit.getId())).isInstanceOf(BusinessException.class);
        appointments.complete(doctor.getId(), visit.getId());
        assertThat(appointments.getForDoctor(visit.getId(), doctor.getId()).getStatus()).isEqualTo(AppointmentStatus.COMPLETED);
    }

    @Test
    void reviewIsAllowedOnceAndOnlyAfterVisit() {
        Appointment visit = given.inProgress(patient, doctor);
        assertThatThrownBy(() -> reviews.add(patient.getId(), visit.getId(), review(5))).isInstanceOf(BusinessException.class);

        appointments.complete(doctor.getId(), visit.getId());
        reviews.add(patient.getId(), visit.getId(), review(4));
        assertThatThrownBy(() -> reviews.add(patient.getId(), visit.getId(), review(1))).isInstanceOf(BusinessException.class);

        Doctor profile = given.profileOf(doctor);
        assertThat(profile.getRating()).isEqualByComparingTo("4.0");
        assertThat(profile.getTotalReviews()).isEqualTo(1);
    }

    @Test
    void prescriptionMedicineIsSoldOnlyWithPrescription() {
        Medicine medicine = medicines.findAllByOrderByName().stream()
                .filter(Medicine::isPrescriptionRequired).findFirst().orElseThrow();
        Map<Long, Integer> cart = Map.of(medicine.getId(), 2);
        assertThatThrownBy(() -> pharmacy.placeOrder(patient.getId(), cart))
                .isInstanceOf(BusinessException.class).hasMessageContaining("по рецепту");

        Appointment visit = given.inProgress(patient, doctor);
        PrescriptionForm form = new PrescriptionForm();
        form.setMedicineId(medicine.getId());
        form.setDosage("1 таблетка в день");
        records.addPrescription(doctor.getId(), visit.getId(), form);

        MedicineOrder order = pharmacy.placeOrder(patient.getId(), cart);
        assertThat(order.getTotal()).isEqualByComparingTo(medicine.getPrice().multiply(BigDecimal.valueOf(2)));

        pharmacy.advance(order.getId());
        assertThatThrownBy(() -> pharmacy.cancelByPatient(patient.getId(), order.getId())).isInstanceOf(BusinessException.class);
        Long stranger = given.user(Role.PATIENT).getId();
        assertThatThrownBy(() -> pharmacy.cancelByPatient(stranger, order.getId())).isInstanceOf(NotFoundException.class);
    }

    @Test
    void seriesOfMessagesGivesOneNotification() {
        Appointment visit = given.inProgress(patient, doctor);
        long before = notifications.countUnread(doctor.getId());
        chat.send(visit.getId(), patient.getId(), "Здравствуйте");
        chat.send(visit.getId(), patient.getId(), "Вы здесь?");
        assertThat(notifications.countUnread(doctor.getId())).isEqualTo(before + 1);

        assertThat(chat.read(visit.getId(), doctor.getId(), 0L)).hasSize(2).noneMatch(ChatMessageDto::mine);
        chat.send(visit.getId(), patient.getId(), "Спасибо");
        assertThat(notifications.countUnread(doctor.getId())).isEqualTo(before + 2);
    }

    private static MedicalRecordForm record(String diagnosis) {
        MedicalRecordForm form = new MedicalRecordForm();
        form.setDiagnosis(diagnosis);
        return form;
    }

    private static ReviewForm review(int rating) {
        ReviewForm form = new ReviewForm();
        form.setRating(rating);
        return form;
    }
}
