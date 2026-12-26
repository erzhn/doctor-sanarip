package com.telemedicine.system.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Настройки приложения с префиксом app: проверяются при старте. */
@Validated
@ConfigurationProperties("app")
public record AppProperties(@NotNull ZoneId timeZone, @Valid @NotNull Security security, @Valid @NotNull Booking booking,
                            @Valid @NotNull Pharmacy pharmacy, Admin admin) {

    public record Security(
            @NotNull @Size(min = 16, message = "задайте ENCRYPTION_KEY не короче 16 символов (см. .env.example)")
            String encryptionKey,
            String jwtSecret,
            @NotNull Duration jwtTtl) {
    }

    public record Booking(@Min(0) int minHoursBeforeChange, @Min(0) int startMinutesBefore, @Min(1) int maxOpenAppointments) {
    }

    public record Pharmacy(@Min(1) int prescriptionValidDays) {
    }

    public record Admin(String username, String password) {
    }
}
