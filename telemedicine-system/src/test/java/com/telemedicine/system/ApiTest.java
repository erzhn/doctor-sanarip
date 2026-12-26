package com.telemedicine.system;

import com.jayway.jsonpath.JsonPath;
import com.telemedicine.system.dto.PasswordForm;
import com.telemedicine.system.dto.UserForm;
import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.model.User;
import com.telemedicine.system.security.LoginAttempts;
import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.UserDeletionService;
import com.telemedicine.system.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.InvalidDataAccessResourceUsageException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ApiTest extends IntegrationTest {

    @Autowired
    private UserService users;
    @Autowired
    private UserDeletionService deletion;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void otherDatabaseErrorIsNotCalledUnavailability() throws Exception {
        UserPrincipal patient = given.user(Role.PATIENT);
        String token = login(patient);
        jdbc.execute("alter table prescriptions rename to prescriptions_hidden");
        try {
            assertThatThrownBy(() -> mvc.perform(get("/patient/prescriptions").with(user(patient))))
                    .hasCauseInstanceOf(InvalidDataAccessResourceUsageException.class);
            assertThatThrownBy(() -> mvc.perform(get("/api/prescriptions").header("Authorization", token)))
                    .hasCauseInstanceOf(InvalidDataAccessResourceUsageException.class);
        } finally {
            jdbc.execute("alter table prescriptions_hidden rename to prescriptions");
        }
    }

    @Test
    void patientBooksThroughApi() throws Exception {
        UserPrincipal doctor = given.user(Role.DOCTOR);
        Long slotId = given.slot(doctor, 2).getId();
        String token = login(given.user(Role.PATIENT));

        mvc.perform(get("/api/doctors/" + given.profileOf(doctor).getId() + "/slots").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(slotId));
        mvc.perform(book(token, slotId)).andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDING"));
        mvc.perform(book(token, slotId)).andExpect(status().isConflict()).andExpect(jsonPath("$.detail").exists());
        mvc.perform(get("/api/appointments").header("Authorization", token)).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void tokenIsRequiredAndRolesAreChecked() throws Exception {
        mvc.perform(get("/api/doctors")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        mvc.perform(get("/api/me").header("Authorization", "Bearer broken")).andExpect(status().isUnauthorized());

        UserPrincipal doctor = given.user(Role.DOCTOR);
        mvc.perform(book(login(doctor), given.slot(doctor, 2).getId())).andExpect(status().isForbidden());
    }

    @Test
    void foreignRecordIsHidden() throws Exception {
        Appointment visit = given.inProgress(given.user(Role.PATIENT), given.user(Role.DOCTOR));
        mvc.perform(get("/api/appointments/" + visit.getId() + "/record").header("Authorization", login(given.user(Role.PATIENT))))
                .andExpect(status().isNotFound());
    }

    @Test
    void blockingTakesEffectBeforeTokenExpires() throws Exception {
        UserPrincipal patient = given.user(Role.PATIENT);
        String token = login(patient);
        users.setEnabled(given.user(Role.ADMIN).getId(), patient.getId(), false);
        mvc.perform(get("/api/me").header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    @Test
    void passwordChangeRevokesToken() throws Exception {
        UserPrincipal patient = given.user(Role.PATIENT);
        String token = login(patient);
        PasswordForm form = new PasswordForm();
        form.setCurrentPassword(Fixtures.PASSWORD);
        form.setNewPassword("NewPassword2");
        users.changePassword(patient.getId(), form, "session");
        mvc.perform(get("/api/me").header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenOfDeletedUserDoesNotFitNewOwnerOfLogin() throws Exception {
        UserForm form = given.form(Role.PATIENT);
        User before = users.create(form, true);
        String token = login(new UserPrincipal(before));
        deletion.delete(given.user(Role.ADMIN).getId(), before.getId());
        mvc.perform(get("/api/me").header("Authorization", token)).andExpect(status().isUnauthorized());

        users.create(form, true);
        mvc.perform(get("/api/me").header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    @Test
    void passwordGuessingIsStopped() throws Exception {
        UserPrincipal patient = given.user(Role.PATIENT);
        for (int i = 0; i < LoginAttempts.MAX_PER_LOGIN; i++) {
            mvc.perform(credentials(patient, "wrong" + i)).andExpect(status().isUnauthorized());
        }
        mvc.perform(credentials(patient, Fixtures.PASSWORD)).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.detail").value("Слишком много попыток входа. Подождите 15 минут и попробуйте снова"));
    }

    @Test
    void badRequestsGetClearAnswers() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"nobody\",\"password\":\"x\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.detail").value("Неверный логин или пароль"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void documentationIsPublished() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/auth/login']").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearer.scheme").value("bearer"));
    }

    private String login(UserPrincipal user) throws Exception {
        String body = mvc.perform(credentials(user, Fixtures.PASSWORD))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.accessToken");
    }

    private static MockHttpServletRequestBuilder credentials(UserPrincipal user, String password) {
        return post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(user.getUsername(), password));
    }

    private static MockHttpServletRequestBuilder book(String token, Long slotId) {
        return post("/api/appointments").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"slotId\":%d}".formatted(slotId));
    }
}
