package com.telemedicine.system.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MedicineForm {

    @NotBlank(message = "Укажите название")
    @Size(max = 150, message = "Название: не длиннее 150 символов")
    private String name;

    @Size(max = 500, message = "Описание: не длиннее 500 символов")
    private String description;

    @NotNull(message = "Укажите цену")
    @DecimalMin(value = "0", message = "Цена не может быть отрицательной")
    @Digits(integer = 8, fraction = 2, message = "Проверьте цену")
    private BigDecimal price;

    private boolean prescriptionRequired;
}
