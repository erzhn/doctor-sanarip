package com.telemedicine.system.controller;

import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.exception.DatabaseConnection;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.TransactionException;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.support.RequestContextUtils;

/** Ошибки сайта: понятное сообщение на той же странице или страница 404. */
@Slf4j
@ControllerAdvice
public class WebExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public String business(BusinessException e, HttpServletRequest request) {
        return redirectBack(e.getMessage(), request);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public String conflict(HttpServletRequest request) {
        return redirectBack("Данные только что изменились. Проверьте страницу и повторите действие.", request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public String integrity(DataIntegrityViolationException e, HttpServletRequest request) {
        // Текст исключения содержит значения полей, поэтому в лог идёт только место
        log.warn("Нарушено ограничение БД: {} {}", request.getMethod(), request.getRequestURI());
        return redirectBack("Не удалось сохранить: данные противоречат уже существующим", request);
    }

    /** Остальные ошибки базы возвращаются обратно: для них есть общая страница сбоя. */
    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public String databaseUnavailable(RuntimeException e, HttpServletRequest request, Model model) {
        if (!DatabaseConnection.isLost(e)) {
            throw e;
        }
        log.error("База данных недоступна: {} {}", request.getMethod(), request.getRequestURI());
        model.addAttribute("status", HttpStatus.SERVICE_UNAVAILABLE.value());
        return "error";
    }

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String notFound(NotFoundException e, Model model) {
        model.addAttribute("status", HttpStatus.NOT_FOUND.value());
        model.addAttribute("detail", e.getMessage());
        return "error";
    }

    private static String redirectBack(String message, HttpServletRequest request) {
        RequestContextUtils.getOutputFlashMap(request).put("flashError", message);
        String fallback = request.getUserPrincipal() instanceof Authentication auth
                && auth.getPrincipal() instanceof UserPrincipal user ? HomeController.dashboardOf(user) : "/login";
        return PreviousPage.redirect(request, fallback);
    }
}
