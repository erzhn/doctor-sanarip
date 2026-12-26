package com.telemedicine.system;

import com.telemedicine.system.config.AdminInitializer;
import com.telemedicine.system.config.AppProperties;
import com.telemedicine.system.config.TimeZoneConfig;
import com.telemedicine.system.repository.UserRepository;
import com.telemedicine.system.service.UserService;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.time.ZoneId;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.*;

/** Настройки, которые действуют при запуске. */
class StartupTest {

    @EnableConfigurationProperties(AppProperties.class)
    static class Settings {
    }

    @Test
    void timeZoneDoesNotDependOnServer() {
        TimeZone before = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            ApplicationContextRunner app = new ApplicationContextRunner()
                    .withUserConfiguration(Settings.class, TimeZoneConfig.class)
                    .withPropertyValues("app.security.encryption-key=test-encryption-key", "app.security.jwt-ttl=1h",
                            "app.booking.min-hours-before-change=2", "app.booking.start-minutes-before=15",
                            "app.booking.max-open-appointments=5", "app.pharmacy.prescription-valid-days=30");
            app.withPropertyValues("app.time-zone=Asia/Bishkek").run(context ->
                    assertThat(ZoneId.systemDefault()).isEqualTo(ZoneId.of("Asia/Bishkek")));
            app.withPropertyValues("app.time-zone=Asia/Nowhere").run(context -> assertThat(context).hasFailed());
        } finally {
            TimeZone.setDefault(before);
        }
    }

    @Test
    void firstAdminNeedsRealPassword() {
        UserService users = mock(UserService.class);
        assertThatThrownBy(() -> initializer(users, "123").run(null)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_PASSWORD").hasMessageContaining("не короче 8 символов");
        verify(users, never()).create(any(), anyBoolean());

        initializer(users, "long-enough").run(null);
        verify(users).create(any(), anyBoolean());
    }

    private static AdminInitializer initializer(UserService users, String password) {
        AppProperties properties = new AppProperties(null, null, null, null, new AppProperties.Admin("admin", password));
        ValidatorFactory validation = Validation.buildDefaultValidatorFactory();
        return new AdminInitializer(mock(UserRepository.class), users, properties, validation.getValidator());
    }
}
