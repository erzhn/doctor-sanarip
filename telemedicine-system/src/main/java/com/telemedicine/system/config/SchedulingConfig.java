package com.telemedicine.system.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Включает фоновые задачи, например отмену неподтверждённых записей. */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
