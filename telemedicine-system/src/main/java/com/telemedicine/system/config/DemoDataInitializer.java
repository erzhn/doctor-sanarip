package com.telemedicine.system.config;

import com.telemedicine.system.dto.MedicalRecordForm;
import com.telemedicine.system.dto.PrescriptionForm;
import com.telemedicine.system.dto.ReviewForm;
import com.telemedicine.system.dto.SlotForm;
import com.telemedicine.system.dto.UserForm;
import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.AppointmentStatus;
import com.telemedicine.system.model.Doctor;
import com.telemedicine.system.model.DoctorSlot;
import com.telemedicine.system.model.Medicine;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.model.User;
import com.telemedicine.system.repository.AppointmentRepository;
import com.telemedicine.system.repository.DoctorSlotRepository;
import com.telemedicine.system.repository.MedicineRepository;
import com.telemedicine.system.repository.SpecialtyRepository;
import com.telemedicine.system.repository.UserRepository;
import com.telemedicine.system.service.AppointmentService;
import com.telemedicine.system.service.DoctorService;
import com.telemedicine.system.service.MedicalRecordService;
import com.telemedicine.system.service.ReviewService;
import com.telemedicine.system.service.SlotService;
import com.telemedicine.system.service.UserService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Профиль demo: наполняет пустую базу учебными данными, чтобы сразу показать все роли. */
@Slf4j
@Component
@Profile("demo")
@Order(1)
@RequiredArgsConstructor
public class DemoDataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final SpecialtyRepository specialtyRepository;
    private final MedicineRepository medicineRepository;
    private final AppointmentRepository appointmentRepository;
    private final DoctorSlotRepository slotRepository;
    private final UserService userService;
    private final DoctorService doctorService;
    private final SlotService slotService;
    private final AppointmentService appointmentService;
    private final MedicalRecordService medicalRecordService;
    private final ReviewService reviewService;

    @Value("${app.demo.password}")
    private String password;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }
        user("admin", "Администратор", Role.ADMIN, null);
        User asanov = user("asanov", "Асанов Бакыт", Role.DOCTOR, "Терапевт");
        User sadykova = user("sadykova", "Садыкова Айгуль", Role.DOCTOR, "Кардиолог");
        User ivanov = user("ivanov", "Иванов Сергей", Role.DOCTOR, "ЛОР");
        User patient = user("patient", "Токтогулова Нурай", Role.PATIENT, null);

        describe(asanov, "Первичный приём, профилактика, направление к узким специалистам.", 12, "800");
        describe(sadykova, "Нарушения ритма, гипертония, подбор терапии.", 9, "1200");
        describe(ivanov, "Лечение уха, горла и носа у взрослых.", 6, "900");

        for (User doctor : List.of(asanov, sadykova, ivanov)) {
            SlotForm slots = new SlotForm();
            slots.setDate(LocalDate.now().plusDays(1));
            slots.setFrom(LocalTime.of(9, 0));
            slots.setTo(LocalTime.of(13, 0));
            slots.setDurationMinutes(30);
            slots.setDays(7);
            slotService.publish(doctor.getId(), slots);
        }
        completedVisit(patient, asanov);
        bookFirstFree(patient, sadykova);
        log.info("Добавлены демонстрационные данные");
    }

    private User user(String username, String fullName, Role role, String specialty) {
        UserForm form = new UserForm();
        form.setUsername(username);
        form.setPassword(password);
        form.setFullName(fullName);
        form.setRole(role);
        if (specialty != null) {
            form.setSpecialtyId(specialtyRepository.findAll().stream()
                    .filter(s -> s.getName().equals(specialty)).findFirst().orElseThrow().getId());
        }
        return userService.create(form, true);
    }

    private void describe(User doctorUser, String bio, int years, String price) {
        Doctor doctor = doctorService.getByUserId(doctorUser.getId());
        doctor.setBio(bio);
        doctor.setYearsExperience(years);
        doctor.setConsultationPrice(new BigDecimal(price));
        doctor.setLanguages("Русский, кыргызский");
    }

    private void bookFirstFree(User patient, User doctorUser) {
        Doctor doctor = doctorService.getByUserId(doctorUser.getId());
        DoctorSlot slot = slotRepository.findFree(doctor.getId(), LocalDateTime.now()).get(0);
        Appointment appointment = appointmentService.book(patient.getId(), slot.getId());
        appointmentService.confirm(doctorUser.getId(), appointment.getId());
    }

    private void completedVisit(User patient, User doctorUser) {
        LocalDateTime start = LocalDate.now().minusDays(3).atTime(10, 0);
        Appointment visit = new Appointment();
        visit.setPatient(patient);
        visit.setDoctor(doctorService.getByUserId(doctorUser.getId()));
        visit.setDateTime(start);
        visit.setStatus(AppointmentStatus.COMPLETED);
        visit.setStartedAt(start);
        visit.setFinishedAt(start.plusMinutes(25));
        appointmentRepository.save(visit);

        MedicalRecordForm record = new MedicalRecordForm();
        record.setDiagnosis("Острый бронхит");
        record.setNotes("Кашель пять дней, температура до 37,8.");
        record.setRecommendations("Тёплое питьё, повторный приём через неделю.");
        medicalRecordService.save(doctorUser.getId(), visit.getId(), record);

        PrescriptionForm prescription = new PrescriptionForm();
        prescription.setMedicineId(medicineRepository.findAllByOrderByName().stream()
                .filter(Medicine::isPrescriptionRequired).findFirst().orElseThrow().getId());
        prescription.setQuantity(2);
        prescription.setDosage("1 таблетка 1 раз в день");
        prescription.setInstructions("После еды, 3 дня");
        medicalRecordService.addPrescription(doctorUser.getId(), visit.getId(), prescription);

        ReviewForm review = new ReviewForm();
        review.setRating(5);
        review.setComment("Всё подробно объяснили, спасибо.");
        reviewService.add(patient.getId(), visit.getId(), review);
    }
}
