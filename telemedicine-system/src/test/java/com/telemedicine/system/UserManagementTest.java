package com.telemedicine.system;

import com.telemedicine.system.dto.UserForm;
import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.repository.DoctorSlotRepository;
import com.telemedicine.system.repository.UserRepository;
import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.AppointmentService;
import com.telemedicine.system.service.NotificationService;
import com.telemedicine.system.service.PharmacyService;
import com.telemedicine.system.service.UserDeletionService;
import com.telemedicine.system.service.UserService;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Администратор изменяет и удаляет пользователей (UC-9). */
@ExtendWith(OutputCaptureExtension.class)
class UserManagementTest extends IntegrationTest {

    @Autowired
    private UserRepository users;
    @Autowired
    private UserService userService;
    @Autowired
    private UserDeletionService deletion;
    @Autowired
    private DoctorSlotRepository slots;
    @Autowired
    private AppointmentService appointments;
    @Autowired
    private PharmacyService pharmacy;
    @Autowired
    private NotificationService notifications;

    private UserPrincipal admin;

    @BeforeEach
    void setUp() {
        admin = given.user(Role.ADMIN);
    }

    @Test
    void adminEditsPersonalData() throws Exception {
        UserPrincipal patient = given.user(Role.PATIENT);
        mvc.perform(get(page(patient)).with(user(admin))).andExpect(content().string(containsString(patient.getUsername())));
        mvc.perform(post(page(patient)).with(user(admin)).with(csrf()).param("fullName", "Новое Имя").param("phone", "+996 700 111 222"))
                .andExpect(redirectedUrl(page(patient)));
        assertThat(userService.getById(patient.getId()).getFullName()).isEqualTo("Новое Имя");
        assertThat(userService.getById(patient.getId()).getPhone()).isEqualTo("+996 700 111 222");

        mvc.perform(post(page(patient)).with(user(admin)).with(csrf()).param("fullName", " "))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Укажите ФИО")));
    }

    @Test
    void unusedAccountIsDeletedAndSignedOut() throws Exception {
        UserPrincipal patient = given.user(Role.PATIENT);
        notifications.send(users.getReferenceById(patient.getId()), "Проверка", "Текст", null);
        MockHttpSession session = (MockHttpSession) mvc.perform(formLogin().user(patient.getUsername()).password(Fixtures.PASSWORD))
                .andReturn().getRequest().getSession();

        delete(patient).andExpect(redirectedUrl("/admin/users"));

        assertThat(users.existsById(patient.getId())).isFalse();
        mvc.perform(get("/patient/dashboard").session(session)).andExpect(redirectedUrl("/login?expired"));
        mvc.perform(formLogin().user(patient.getUsername()).password(Fixtures.PASSWORD)).andExpect(unauthenticated());
    }

    @Test
    void unusedDoctorIsDeletedWithSchedule() throws Exception {
        UserPrincipal doctor = given.user(Role.DOCTOR);
        Long slotId = given.slot(doctor, 2).getId();
        delete(doctor).andExpect(redirectedUrl("/admin/users"));
        assertThat(users.existsById(doctor.getId())).isFalse();
        assertThat(slots.existsById(slotId)).isFalse();
    }

    @Test
    void peopleWithHistoryAreKept() throws Exception {
        UserPrincipal patient = given.user(Role.PATIENT);
        UserPrincipal doctor = given.user(Role.DOCTOR);
        appointments.cancelByPatient(patient.getId(), given.booked(patient, doctor).getId());
        UserPrincipal buyer = given.user(Role.PATIENT);
        Long medicine = pharmacy.findCatalog().stream().filter(m -> !m.isPrescriptionRequired()).findFirst().orElseThrow().getId();
        pharmacy.placeOrder(buyer.getId(), Map.of(medicine, 1));

        for (UserPrincipal who : List.of(patient, doctor, buyer)) {
            delete(who).andExpect(flash().attribute("flashError", containsString("Заблокируйте")));
            assertThat(users.existsById(who.getId())).isTrue();
        }
        delete(admin).andExpect(flash().attribute("flashError", "Нельзя удалить самого себя"));
        assertThat(users.existsById(admin.getId())).isTrue();
    }

    /** Врача удаляют в тот момент, когда к нему записываются: остаётся либо врач с записью, либо ничего. */
    @Test
    void deletionAndBookingDoNotMix() throws Exception {
        for (int round = 0; round < 10; round++) {
            UserPrincipal patient = given.user(Role.PATIENT);
            UserPrincipal doctor = given.user(Role.DOCTOR);
            Long slotId = given.slot(doctor, 2).getId();
            int successful = Parallel.countSuccessful(List.of(
                    () -> deletion.delete(admin.getId(), doctor.getId()),
                    () -> {
                        try {
                            appointments.book(patient.getId(), slotId);
                        } catch (NotFoundException e) {
                            throw new BusinessException("Врача уже удалили");
                        }
                    }));
            assertThat(successful).isEqualTo(1);
            assertThat(appointments.findForPatient(patient.getId())).hasSize(users.existsById(doctor.getId()) ? 1 : 0);
        }
    }

    @Test
    void loginDoesNotGetIntoLog(CapturedOutput log) throws Exception {
        UserForm form = given.form(Role.PATIENT);
        form.setUsername("secret.login.for.log");
        int successful = Parallel.countSuccessful(Collections.nCopies(6, () -> userService.create(form, false)));
        assertThat(successful).isEqualTo(1);
        // Временная база пишет свой журнал сюда же, а проверяется журнал приложения
        List<String> ours = log.getAll().lines().filter(line -> !line.contains("EmbeddedPostgres")).toList();
        assertThat(ours).as("база отклонила одновременную регистрацию").anyMatch(line -> line.contains("users_username_key"));
        assertThat(ours).noneMatch(line -> line.contains("secret.login.for.log"));
    }

    private ResultActions delete(UserPrincipal who) throws Exception {
        return mvc.perform(post(page(who) + "/delete").with(user(admin)).with(csrf()));
    }

    private static String page(UserPrincipal who) {
        return "/admin/users/" + who.getId();
    }
}
