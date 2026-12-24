package com.telemedicine.system.controller;

import com.telemedicine.system.exception.BusinessException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;

/** Для коротких форм: первая ошибка проверки показывается сообщением над страницей. */
final class FormErrors {

    private FormErrors() {
    }

    static void throwFirst(BindingResult errors) {
        if (errors.hasErrors()) {
            FieldError field = errors.getFieldError();
            boolean unreadable = field != null && field.isBindingFailure();
            throw new BusinessException(unreadable
                    ? "Проверьте заполнение формы"
                    : errors.getAllErrors().get(0).getDefaultMessage());
        }
    }
}
