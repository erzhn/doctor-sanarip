package com.telemedicine.system.dto;

import com.telemedicine.system.model.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ProfileForm {

    @NotBlank(message = "Укажите ФИО")
    @Size(max = 160, message = "ФИО: не длиннее 160 символов")
    private String fullName;

    @Size(max = 30, message = "Телефон: не длиннее 30 символов")
    @Pattern(regexp = "[0-9+() -]*", message = "Телефон может содержать цифры, пробелы и знаки + ( ) -")
    private String phone;

    @Email(message = "Проверьте адрес почты")
    @Size(max = 120, message = "Почта: не длиннее 120 символов")
    private String email;

    public ProfileForm(User user) {
        this.fullName = user.getFullName();
        this.phone = user.getPhone();
        this.email = user.getEmail();
    }
}
