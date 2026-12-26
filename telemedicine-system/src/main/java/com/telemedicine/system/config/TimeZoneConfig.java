package com.telemedicine.system.config;

import jakarta.annotation.PostConstruct;
import java.util.TimeZone;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;

/** Время приёмов местное для клиники, даже если сервер работает по UTC. */
@Configuration
@RequiredArgsConstructor
public class TimeZoneConfig {

    private final AppProperties properties;

    @PostConstruct
    void apply() {
        TimeZone.setDefault(TimeZone.getTimeZone(properties.timeZone()));
    }
}
