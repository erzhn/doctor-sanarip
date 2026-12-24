package com.telemedicine.system.dto;

import com.telemedicine.system.model.Doctor;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class DoctorProfileForm {

    @NotNull(message = "Выберите специальность")
    private Long specialtyId;

    @Size(max = 2000, message = "Описание: не длиннее 2000 символов")
    private String bio;

    @NotNull(message = "Укажите стаж")
    @Min(value = 0, message = "Стаж не может быть отрицательным")
    @Max(value = 70, message = "Проверьте стаж")
    private Integer yearsExperience;

    @NotNull(message = "Укажите стоимость")
    @DecimalMin(value = "0", message = "Стоимость не может быть отрицательной")
    @Digits(integer = 8, fraction = 2, message = "Проверьте стоимость")
    private BigDecimal consultationPrice;

    @NotBlank(message = "Укажите языки приёма")
    @Size(max = 120, message = "Языки: не длиннее 120 символов")
    private String languages;

    public DoctorProfileForm(Doctor doctor) {
        this.specialtyId = doctor.getSpecialty().getId();
        this.bio = doctor.getBio();
        this.yearsExperience = doctor.getYearsExperience();
        this.consultationPrice = doctor.getConsultationPrice();
        this.languages = doctor.getLanguages();
    }
}
