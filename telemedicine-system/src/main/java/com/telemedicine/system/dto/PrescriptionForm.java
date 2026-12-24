package com.telemedicine.system.dto;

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

    @NotBlank(message = "Укажите дозировку")
    @Size(max = 200, message = "Дозировка: не длиннее 200 символов")
    private String dosage;

    @Size(max = 500, message = "Инструкция: не длиннее 500 символов")
    private String instructions;
}
