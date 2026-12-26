package com.telemedicine.system.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PrescriptionForm {

    @NotNull(message = "Выберите лекарство")
    private Long medicineId;

    @Min(value = 1, message = "Упаковок: от 1 до 20")
    @Max(value = 20, message = "Упаковок: от 1 до 20")
    private int quantity = 1;

    @NotBlank(message = "Укажите дозировку")
    @Size(max = 200, message = "Дозировка: не длиннее 200 символов")
    private String dosage;

    @Size(max = 500, message = "Инструкция: не длиннее 500 символов")
    private String instructions;
}
