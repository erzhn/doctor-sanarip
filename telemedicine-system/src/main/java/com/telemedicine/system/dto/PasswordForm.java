package com.telemedicine.system.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PasswordForm {

    @NotBlank(message = "Введите текущий пароль")
    private String currentPassword;

    @NotNull(message = "Введите новый пароль")
    @Size(min = 8, message = "Пароль: не короче 8 символов")
    private String newPassword;

    @AssertTrue(message = "Слишком длинный пароль")
    public boolean isPasswordFitsBcrypt() {
        return newPassword == null || newPassword.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
