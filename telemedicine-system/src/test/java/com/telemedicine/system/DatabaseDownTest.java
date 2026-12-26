package com.telemedicine.system;

import com.jayway.jsonpath.JsonPath;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.security.UserPrincipal;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Останавливает свою копию PostgreSQL и проверяет, что посетитель видит понятное сообщение, а не сбой. */
@DirtiesContext
@TestPropertySource(properties = "spring.datasource.hikari.connection-timeout=1000")
class DatabaseDownTest extends IntegrationTest {

    /** Пул проверяет только соединения, которые простаивали дольше этого срока. */
    private static final String UNCHECKED_FOR = "com.zaxxer.hikari.aliveBypassWindowMs";

    @Autowired
    private EmbeddedPostgres postgres;
    @Autowired
    private HikariDataSource dataSource;

    /** Срок больше длины теста, поэтому запросы получат из пула оборванные соединения. */
    @BeforeAll
    static void doNotCheckConnections() {
        System.setProperty(UNCHECKED_FOR, "3600000");
    }

    @AfterAll
    static void checkConnections() {
        System.clearProperty(UNCHECKED_FOR);
    }

    @Test
    void siteAndApiExplainThatServiceIsUnavailable() throws Exception {
        UserPrincipal patient = given.user(Role.PATIENT);
        String credentials = "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(patient.getUsername(), Fixtures.PASSWORD);
        String token = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(credentials)).andReturn().getResponse().getContentAsString(), "$.accessToken");

        HikariPoolMXBean pool = dataSource.getHikariPoolMXBean();
        assertThat(pool.getIdleConnections()).as("оборванных соединений хватит на все запросы").isGreaterThanOrEqualTo(8);
        postgres.close();

        // Связь обрывается посреди запроса
        expectUnavailable(patient, credentials, token);
        // Соединений больше нет, новое открыть нельзя
        pool.softEvictConnections();
        expectUnavailable(patient, credentials, token);
    }

    private void expectUnavailable(UserPrincipal patient, String credentials, String token) throws Exception {
        mvc.perform(get("/patient/dashboard").with(user(patient))).andExpect(status().isServiceUnavailable())
                .andExpect(content().string(containsString("Сервис временно недоступен")));
        // Эта страница сама к базе не обращается, но в меню нужны имя и уведомления
        mvc.perform(get("/video-consultation").with(user(patient))).andExpect(status().isServiceUnavailable())
                .andExpect(content().string(containsString("Сервис временно недоступен")));
        mvc.perform(get("/login").with(anonymous())).andExpect(status().isOk());
        mvc.perform(formLogin().user(patient.getUsername()).password(Fixtures.PASSWORD))
                .andExpect(redirectedUrl("/login?unavailable"));

        mvc.perform(get("/api/appointments").header("Authorization", token)).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").exists());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(credentials))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.status").value(503));
    }
}
