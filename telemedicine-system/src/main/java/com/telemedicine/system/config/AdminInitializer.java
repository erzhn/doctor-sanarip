package com.telemedicine.system.config;

import com.telemedicine.system.dto.UserForm;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.repository.UserRepository;
import com.telemedicine.system.service.UserService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Создаёт первого администратора из ADMIN_USERNAME и ADMIN_PASSWORD, если в базе нет ни одного. */
@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
public class AdminInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final UserService userService;
    private final AppProperties properties;
    private final Validator validator;

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(Role.ADMIN)) {
            return;
        }
        AppProperties.Admin admin = properties.admin();
        if (admin == null || admin.username().isBlank() || admin.password().isBlank()) {
            log.warn("В базе нет администратора. Задайте ADMIN_USERNAME и ADMIN_PASSWORD и перезапустите приложение");
            return;
        }
        UserForm form = new UserForm();
        form.setUsername(admin.username());
        form.setPassword(admin.password());
        form.setFullName("Администратор");
        form.setRole(Role.ADMIN);
        // Те же правила, что и на странице регистрации: пароль «123» не подойдёт
        Set<ConstraintViolation<UserForm>> mistakes = validator.validate(form);
        if (!mistakes.isEmpty()) {
            throw new IllegalStateException("Администратор не создан, исправьте ADMIN_USERNAME и ADMIN_PASSWORD. "
                    + mistakes.stream().map(ConstraintViolation::getMessage).sorted().collect(Collectors.joining(". ")));
        }
        userService.create(form, true);
        log.info("Создан первый администратор");
    }
}
