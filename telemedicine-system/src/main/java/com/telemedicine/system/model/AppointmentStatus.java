package com.telemedicine.system.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AppointmentStatus {
    PENDING("Ожидает подтверждения", "warning"),
    CONFIRMED("Подтверждена", "success"),
    IN_PROGRESS("Идёт консультация", "info"),
    COMPLETED("Завершена", "neutral"),
    CANCELLED("Отменена", "danger");

    /** Название для интерфейса. */
    private final String title;

    /** CSS-модификатор значка статуса. */
    private final String badge;
}
