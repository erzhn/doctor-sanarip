package com.telemedicine.system.dto;

import com.telemedicine.system.model.Role;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import lombok.Getter;
import lombok.Setter;

/** Регистрация и создание пользователя администратором. */
@Getter
@Setter
public class UserForm {

    @NotBlank(message = "Укажите логин")
    @Size(min = 3, max = 50, message = "Логин: от 3 до 50 символов")
    @Pattern(regexp = "[\\p{L}0-9._-]*", message = "В логине можно использовать буквы, цифры, точку, дефис и подчёркивание")
    private String username;

    @NotNull(message = "Придумайте пароль")
    @Size(min = 8, message = "Пароль: не короче 8 символов")
    private String password;

    @NotBlank(message = "Укажите ФИО")
    @Size(max = 160, message = "ФИО: не длиннее 160 символов")
    private String fullName;

    @Size(max = 30, message = "Телефон: не длиннее 30 символов")
    @Pattern(regexp = "[0-9+() -]*", message = "Телефон может содержать цифры, пробелы и знаки + ( ) -")
    private String phone;

    @Email(message = "Проверьте адрес почты")
    @Size(max = 120, message = "Почта: не длиннее 120 символов")
    private String email;

    @NotNull(message = "Выберите роль")
    private Role role;

    private Long specialtyId;

    @Size(max = 2000, message = "Описание: не длиннее 2000 символов")
    private String bio;

    @AssertTrue(message = "Выберите специальность врача")
    public boolean isSpecialtyChosen() {
        return role != Role.DOCTOR || specialtyId != null;
    }

    /** BCrypt учитывает только первые 72 байта, а русская буква занимает два. */
    @AssertTrue(message = "Слишком длинный пароль")
    public boolean isPasswordFitsBcrypt() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
