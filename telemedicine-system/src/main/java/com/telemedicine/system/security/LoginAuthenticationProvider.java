package com.telemedicine.system.security;

import com.telemedicine.system.service.UserService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Component;

/** Проверка логина и пароля с ограничением числа попыток. Общая для сайта и REST API. */
@Component
public class LoginAuthenticationProvider extends DaoAuthenticationProvider {

    private final LoginAttempts attempts;

    public LoginAuthenticationProvider(CustomUserDetailsService users, PasswordEncoder passwordEncoder, LoginAttempts attempts) {
        super(users);
        setPasswordEncoder(passwordEncoder);
        this.attempts = attempts;
    }

    @Override
    public Authentication authenticate(Authentication authentication) {
        String login = UserService.normalizeUsername(authentication.getName());
        String address = authentication.getDetails() instanceof WebAuthenticationDetails details
                ? details.getRemoteAddress() : "";
        attempts.begin(login, address);
        try {
            Authentication result = super.authenticate(authentication);
            attempts.succeeded(login, address);
            return result;
        } catch (BadCredentialsException e) {
            throw e;
        } catch (AuthenticationException e) {
            attempts.notChecked(login, address);
            throw e;
        }
    }
}
