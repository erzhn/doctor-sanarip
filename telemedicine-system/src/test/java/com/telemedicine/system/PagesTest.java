package com.telemedicine.system;

import com.telemedicine.system.dto.MedicalRecordForm;
import com.telemedicine.system.dto.PrescriptionForm;
import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.AppointmentService;
import com.telemedicine.system.service.MedicalRecordService;
import com.telemedicine.system.service.PharmacyService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Каждая страница открывается с настоящими данными: ошибка в шаблоне роняет тест. */
class PagesTest extends IntegrationTest {

    @Autowired
    private AppointmentService appointments;
    @Autowired
    private MedicalRecordService records;
    @Autowired
    private PharmacyService pharmacy;

    private UserPrincipal doctor;
    private UserPrincipal patient;
    private Appointment visit;

    @BeforeEach
    void setUp() {
        doctor = given.user(Role.DOCTOR);
        patient = given.user(Role.PATIENT);
        visit = given.inProgress(patient, doctor);
        MedicalRecordForm record = new MedicalRecordForm();
        record.setDiagnosis("Ринит");
        record.setRecommendations("Покой");
        records.save(doctor.getId(), visit.getId(), record);
        PrescriptionForm prescription = new PrescriptionForm();
        prescription.setMedicineId(pharmacy.findCatalog().get(0).getId());
        prescription.setDosage("2 раза в день");
        records.addPrescription(doctor.getId(), visit.getId(), prescription);
        given.slot(doctor, 6);
    }

    @Test
    void publicPages() throws Exception {
        for (String url : List.of("/", "/login", "/login?error", "/register", "/css/style.css", "/js/chat.js", "/favicon.svg")) {
            mvc.perform(get(url)).andExpect(status().isOk());
        }
    }

    @Test
    void patientPages() throws Exception {
        pharmacy.placeOrder(patient.getId(), Map.of(pharmacy.findCatalog().get(0).getId(), 1));
        Long doctorId = given.profileOf(doctor).getId();
        open(patient, "/patient/dashboard", "Идёт консультация");
        open(patient, "/patient/doctors?q=ТЕСТОВЫЙ&sort=rating", "Записаться");
        open(patient, "/patient/doctors?q=нет-такого-врача", "Никого не нашли");
        open(patient, "/patient/doctors?specialtyId=&minRating=&sort=price", "Врачи");
        open(patient, "/patient/doctor/" + doctorId, "Отзывов пока нет");
        open(patient, "/patient/book-appointment/" + doctorId, "10:00");
        open(patient, "/patient/appointments/" + visit.getId(), "Ринит");
        open(patient, "/patient/prescriptions", "2 раза в день");
        open(patient, "/patient/pharmacy", "В корзину");
        open(patient, "/patient/cart", "Корзина пуста");
        open(patient, "/patient/orders", "Новый");
        open(patient, "/chat/" + visit.getId(), "chat-form");
        open(patient, "/notifications", "Врач выписал рецепт");
        open(patient, "/profile", "Личные данные");
        open(patient, "/video-consultation", "в разработке");
        open(patient, "/payment", "в разработке");
    }

    @Test
    void completedVisitOffersReviewAndShowsStars() throws Exception {
        appointments.complete(doctor.getId(), visit.getId());
        open(patient, "/patient/appointments/" + visit.getId(), "Оставить отзыв");
        mvc.perform(post("/patient/appointments/" + visit.getId() + "/review").with(user(patient)).with(csrf())
                .param("rating", "4").param("comment", "Хорошо")).andExpect(status().is3xxRedirection());
        open(patient, "/patient/doctor/" + given.profileOf(doctor).getId(), "★★★★☆");
    }

    @Test
    void doctorPages() throws Exception {
        open(doctor, "/doctor/dashboard", "Идёт консультация");
        open(doctor, "/doctor/slots", "10:00");
        open(doctor, "/doctor/consultation/" + visit.getId(), "Ринит");
        open(doctor, "/chat/" + visit.getId(), "chat-form");
        open(doctor, "/profile", "Данные врача");
        mvc.perform(post("/doctor/consultation/" + visit.getId() + "/record").with(user(doctor)).with(csrf())
                        .param("diagnosis", "").param("notes", "Набранный текст"))
                .andExpect(content().string(containsString("Укажите диагноз")))
                .andExpect(content().string(containsString("Набранный текст")));
    }

    @Test
    void adminPages() throws Exception {
        pharmacy.placeOrder(patient.getId(), Map.of(pharmacy.findCatalog().get(0).getId(), 1));
        UserPrincipal admin = given.user(Role.ADMIN);
        open(admin, "/admin/dashboard", "Записи по статусам");
        open(admin, "/admin/users", "Новый пользователь");
        open(admin, "/admin/appointments", "Идёт консультация");
        open(admin, "/admin/orders", "Перевести: Собирается");
        open(admin, "/admin/directories", "Кардиолог");
    }

    @Test
    void cartKeepsMedicinesBetweenRequests() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String medicine = pharmacy.findCatalog().stream().filter(m -> !m.isPrescriptionRequired()).findFirst().orElseThrow().getId().toString();
        mvc.perform(post("/patient/cart/add").session(session).with(user(patient)).with(csrf()).param("medicineId", medicine));
        mvc.perform(get("/patient/cart").session(session).with(user(patient)))
                .andExpect(content().string(containsString("Оформить заказ")));
        mvc.perform(post("/patient/orders").session(session).with(user(patient)).with(csrf())).andExpect(redirectedUrl("/patient/orders"));
        assertThat(pharmacy.findOrders(patient.getId())).hasSize(1);
    }

    private void open(UserPrincipal who, String url, String expected) throws Exception {
        mvc.perform(get(url).with(user(who))).andExpect(status().isOk()).andExpect(content().string(containsString(expected)));
    }
}
