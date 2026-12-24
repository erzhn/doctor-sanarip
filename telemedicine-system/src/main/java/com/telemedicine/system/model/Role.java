package com.telemedicine.system.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Role {
    PATIENT("Пациент"),
    DOCTOR("Врач"),
    ADMIN("Администратор");

    /** Название для интерфейса. */
    private final String title;
}
