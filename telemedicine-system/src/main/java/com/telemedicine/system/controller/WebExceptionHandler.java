package com.telemedicine.system.controller;

import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.exception.NotFoundException;
import com.telemedicine.system.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.CannotCreateTransactionException;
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

    @ExceptionHandler({CannotCreateTransactionException.class, DataAccessResourceFailureException.class})
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public String databaseUnavailable(HttpServletRequest request, Model model) {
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
        return "redirect:" + previousPath(request);
    }

    /** Путь страницы, с которой пришёл запрос. Чужой адрес не используется: берётся только путь. */
    private static String previousPath(HttpServletRequest request) {
        String fallback = request.getUserPrincipal() instanceof Authentication auth
                && auth.getPrincipal() instanceof UserPrincipal user ? HomeController.dashboardOf(user) : "/login";
        String referer = request.getHeader("Referer");
        if (referer == null) {
            return fallback;
        }
        try {
            URI uri = URI.create(referer);
            String path = uri.getRawPath();
            boolean samePage = request.getMethod().equals("GET") && request.getRequestURI().equals(path);
            if (path == null || !path.startsWith("/") || path.startsWith("//") || samePage) {
                return fallback;
            }
            return uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery();
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
