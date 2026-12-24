package com.telemedicine.system.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

/** Рабочее время врача, которое делится на слоты одинаковой длины. */
@Getter
@Setter
public class SlotForm {

    @NotNull(message = "Выберите дату")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate date;

    @NotNull(message = "Укажите начало приёма")
    @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
    private LocalTime from;

    @NotNull(message = "Укажите конец приёма")
    @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
    private LocalTime to;

    @NotNull(message = "Укажите длительность")
    @Min(value = 10, message = "Длительность: от 10 минут")
    @Max(value = 180, message = "Длительность: до 180 минут")
    private Integer durationMinutes = 30;

    @NotNull(message = "Укажите число дней")
    @Min(value = 1, message = "Минимум один день")
    @Max(value = 30, message = "Не больше 30 дней")
    private Integer days = 1;

    @AssertTrue(message = "Конец приёма должен быть позже начала")
    public boolean isIntervalValid() {
        return from == null || to == null || to.isAfter(from);
    }
}
