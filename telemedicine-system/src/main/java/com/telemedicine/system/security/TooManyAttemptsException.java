package com.telemedicine.system.security;

import org.springframework.security.core.AuthenticationException;

/** Вход временно закрыт: слишком много неверных паролей подряд. */
public class TooManyAttemptsException extends AuthenticationException {

    public TooManyAttemptsException() {
        super("Слишком много попыток входа. Подождите %d минут и попробуйте снова".formatted(LoginAttempts.WINDOW.toMinutes()));
    }
}
