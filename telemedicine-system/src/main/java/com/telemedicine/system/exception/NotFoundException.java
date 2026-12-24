package com.telemedicine.system.exception;

/** Объекта нет или он недоступен этому пользователю: разницу наружу не показываем. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
