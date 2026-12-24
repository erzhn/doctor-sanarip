package com.telemedicine.system.exception;

/** Нарушено правило предметной области. Текст показывается пользователю как есть. */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
