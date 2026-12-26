package com.telemedicine.system;

import com.telemedicine.system.dto.UserForm;
import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.AppointmentStatus;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.repository.SpecialtyRepository;
import com.telemedicine.system.repository.UserRepository;
import com.telemedicine.system.security.LoginAttempts;
import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.AppointmentService;
import com.telemedicine.system.service.NotificationService;
import com.telemedicine.system.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class WebSecurityTest extends IntegrationTest {

    @Autowired
    private AppointmentService appointments;
    @Autowired
    private NotificationService notifications;
    @Autowired
    private UserRepository users;
    @Autowired
    private UserService userService;
    @Autowired
    private SpecialtyRepository specialties;

    @Test
    void strangerCannotTouchForeignAppointment() throws Exception {
        UserPrincipal owner = given.user(Role.PATIENT);
        UserPrincipal doctor = given.user(Role.DOCTOR);
        Appointment visit = given.inProgress(owner, doctor);
        UserPrincipal stranger = given.user(Role.PATIENT);

        mvc.perform(get("/patient/appointments/" + visit.getId()).with(user(stranger))).andExpect(status().isNotFound());
        mvc.perform(post("/patient/cancel-appointment/" + visit.getId()).with(user(stranger)).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get("/chat/" + visit.getId()).with(user(stranger))).andExpect(status().isNotFound());
        mvc.perform(get("/chat/" + visit.getId() + "/messages").with(user(stranger))).andExpect(status().isNotFound());
        mvc.perform(post("/chat/" + visit.getId() + "/messages").param("text", "взлом").with(user(stranger)).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/doctor/consultation/" + visit.getId()).with(user(given.user(Role.DOCTOR)))).andExpect(status().isNotFound());

        assertThat(appointments.getForPatient(visit.getId(), owner.getId()).getStatus()).isEqualTo(AppointmentStatus.IN_PROGRESS);
    }

    @Test
    void foreignNotificationStaysUnread() throws Exception {
        UserPrincipal owner = given.user(Role.PATIENT);
        notifications.send(users.getReferenceById(owner.getId()), "Личное", "Текст", null);
        Long id = notifications.findLatest(owner.getId()).get(0).getId();

        mvc.perform(post("/notifications/" + id + "/open").with(user(given.user(Role.PATIENT))).with(csrf()))
                .andExpect(status().isNotFound());
        assertThat(notifications.countUnread(owner.getId())).isEqualTo(1);
    }

    @Test
    void sectionsAreSeparatedByRole() throws Exception {
        UserPrincipal patient = given.user(Role.PATIENT);
        mvc.perform(get("/admin/users").with(user(patient))).andExpect(status().isForbidden());
        mvc.perform(get("/doctor/dashboard").with(user(patient))).andExpect(status().isForbidden());
        mvc.perform(get("/patient/dashboard").with(user(given.user(Role.ADMIN)))).andExpect(status().isForbidden());
        mvc.perform(post("/profile/doctor").with(user(patient)).with(csrf())
                .param("specialtyId", "1").param("yearsExperience", "1").param("consultationPrice", "1").param("languages", "Русский"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/patient/dashboard")).andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void changesNeedCsrfToken() throws Exception {
        mvc.perform(post("/notifications/read-all").with(user(given.user(Role.PATIENT)))).andExpect(status().isForbidden());
    }

    @Test
    void doctorWithoutSpecialtyLeavesNoHalfCreatedAccount() throws Exception {
        mvc.perform(registration("nospecialty", "DOCTOR"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Выберите специальность врача")));
        assertThat(users.existsByUsername("nospecialty")).isFalse();
    }

    @Test
    void nobodyCanRegisterAsAdmin() throws Exception {
        mvc.perform(registration("hacker", "ADMIN"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("пациент или врач")));
        assertThat(users.existsByUsername("hacker")).isFalse();
    }

    @Test
    void registeredPatientLogsInWithAnyLetterCase() throws Exception {
        mvc.perform(registration("NewPatient", "PATIENT")).andExpect(redirectedUrl("/login?registered"));
        assertThat(users.findByUsername("newpatient").orElseThrow().getPassword()).startsWith("$2");
        mvc.perform(registration("newpatient", "PATIENT")).andExpect(content().string(containsString("Логин уже занят")));

        mvc.perform(formLogin().user("NEWpatient").password(Fixtures.PASSWORD)).andExpect(authenticated());
        mvc.perform(formLogin().user("newpatient").password("wrong-password")).andExpect(unauthenticated());
        mvc.perform(formLogin().user("' OR 1=1 --").password("x")).andExpect(unauthenticated());
    }

    @Test
    void blockedUserIsSignedOutAndCannotReturn() throws Exception {
        UserPrincipal patient = given.user(Role.PATIENT);
        MockHttpSession session = signIn(patient);
        mvc.perform(get("/patient/dashboard").session(session)).andExpect(status().isOk());

        userService.setEnabled(given.user(Role.ADMIN).getId(), patient.getId(), false);

        mvc.perform(get("/patient/dashboard").session(session)).andExpect(redirectedUrl("/login?expired"));
        mvc.perform(formLogin().user(patient.getUsername()).password(Fixtures.PASSWORD)).andExpect(unauthenticated());
    }

    @Test
    void passwordChangeSignsOutOtherDevicesOnly() throws Exception {
        UserPrincipal patient = given.user(Role.PATIENT);
        MockHttpSession mine = signIn(patient);
        MockHttpSession other = signIn(patient);

        mvc.perform(post("/profile/password").session(mine).with(csrf())
                .param("currentPassword", Fixtures.PASSWORD).param("newPassword", "NewPassword2")).andExpect(redirectedUrl("/profile"));

        mvc.perform(get("/patient/dashboard").session(mine)).andExpect(status().isOk());
        mvc.perform(get("/patient/dashboard").session(other)).andExpect(redirectedUrl("/login?expired"));
    }

    @Test
    void passwordGuessingIsStoppedForThatAddressOnly() throws Exception {
        UserPrincipal patient = given.user(Role.PATIENT);
        for (int i = 0; i < LoginAttempts.MAX_PER_LOGIN; i++) {
            mvc.perform(login(patient, "wrong" + i, "10.0.0.1")).andExpect(redirectedUrl("/login?error"));
        }
        mvc.perform(login(patient, Fixtures.PASSWORD, "10.0.0.1")).andExpect(redirectedUrl("/login?blocked"));
        mvc.perform(get("/login?blocked")).andExpect(content().string(containsString("Слишком много попыток")));
        mvc.perform(login(patient, Fixtures.PASSWORD, "10.0.0.2")).andExpect(redirectedUrl("/home"));
    }

    @Test
    void newSpecialtyNeedsNewApproval() throws Exception {
        UserPrincipal doctor = given.user(Role.DOCTOR);
        UserPrincipal admin = given.user(Role.ADMIN);
        Long before = given.profileOf(doctor).getSpecialty().getId();
        Long after = specialties.findAllByOrderByName().get(1).getId();

        mvc.perform(doctorProfile(doctor, before)).andExpect(redirectedUrl("/profile"));
        assertThat(given.profileOf(doctor).isApproved()).as("та же специальность").isTrue();

        mvc.perform(doctorProfile(doctor, after)).andExpect(flash().attribute("flashMessage", containsString("проверит")));
        assertThat(given.profileOf(doctor).isApproved()).isFalse();
        assertThat(notifications.findLatest(admin.getId()).get(0).getTitle()).isEqualTo("Врач сменил специальность");

        mvc.perform(approval(admin, doctor, before)).andExpect(flash().attribute("flashError", containsString("только что сменил")));
        assertThat(given.profileOf(doctor).isApproved()).isFalse();
        mvc.perform(approval(admin, doctor, after)).andExpect(redirectedUrl("/admin/users"));
        assertThat(given.profileOf(doctor).isApproved()).isTrue();
    }

    @Test
    void businessErrorReturnsToPreviousPageOfThisSiteOnly() throws Exception {
        UserPrincipal patient = given.user(Role.PATIENT);
        mvc.perform(post("/patient/orders").with(user(patient)).with(csrf()).header("Referer", "http://localhost/patient/cart"))
                .andExpect(redirectedUrl("/patient/cart")).andExpect(flash().attribute("flashError", "Корзина пуста"));
        mvc.perform(post("/patient/orders").with(user(patient)).with(csrf()).header("Referer", "https://evil.example//evil.example"))
                .andExpect(redirectedUrl("/patient/dashboard"));
    }

    @Test
    void userTextIsEscaped() throws Exception {
        UserForm form = given.form(Role.PATIENT);
        form.setFullName("<script>alert(1)</script>");
        UserPrincipal patient = new UserPrincipal(userService.create(form, true));
        mvc.perform(get("/patient/dashboard").with(user(patient)))
                .andExpect(content().string(not(containsString("<script>alert(1)"))))
                .andExpect(content().string(containsString("&lt;script&gt;")));
    }

    private MockHttpSession signIn(UserPrincipal who) throws Exception {
        return (MockHttpSession) mvc.perform(formLogin().user(who.getUsername()).password(Fixtures.PASSWORD))
                .andExpect(authenticated()).andReturn().getRequest().getSession();
    }

    private static MockHttpServletRequestBuilder login(UserPrincipal who, String password, String address) {
        return post("/login").with(csrf()).param("username", who.getUsername()).param("password", password)
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                });
    }

    private static MockHttpServletRequestBuilder doctorProfile(UserPrincipal doctor, Long specialtyId) {
        return post("/profile/doctor").with(user(doctor)).with(csrf()).param("specialtyId", specialtyId.toString())
                .param("yearsExperience", "3").param("consultationPrice", "500").param("languages", "Русский");
    }

    private static MockHttpServletRequestBuilder approval(UserPrincipal admin, UserPrincipal doctor, Long specialtyId) {
        return post("/admin/users/" + doctor.getId() + "/approve").with(user(admin)).with(csrf())
                .param("specialtyId", specialtyId.toString());
    }

    private static MockHttpServletRequestBuilder registration(String username, String role) {
        return post("/register").with(csrf()).param("username", username).param("password", Fixtures.PASSWORD)
                .param("fullName", "Проверка Регистрации").param("role", role);
    }
}
