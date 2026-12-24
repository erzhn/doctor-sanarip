package com.telemedicine.system.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum OrderStatus {
    NEW("Новый", "warning"),
    PROCESSING("Собирается", "info"),
    READY("Готов к выдаче", "success"),
    COMPLETED("Выдан", "neutral"),
    CANCELLED("Отменён", "danger");

    /** Название для интерфейса. */
    private final String title;

    /** CSS-модификатор значка статуса. */
    private final String badge;

    /** Следующий шаг обработки заказа или null, если заказ закрыт. */
    public OrderStatus next() {
        return switch (this) {
            case NEW -> PROCESSING;
            case PROCESSING -> READY;
            case READY -> COMPLETED;
            case COMPLETED, CANCELLED -> null;
        };
    }
}
