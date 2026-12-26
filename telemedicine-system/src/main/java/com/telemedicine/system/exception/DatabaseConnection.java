package com.telemedicine.system.exception;

import java.sql.SQLException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.CannotCreateTransactionException;

/** Отличает потерю связи с базой от остальных её ошибок. */
public final class DatabaseConnection {

    private DatabaseConnection() {
    }

    public static boolean isLost(Throwable error) {
        if (error instanceof CannotCreateTransactionException || error instanceof DataAccessResourceFailureException) {
            return true;
        }
        // Связь оборвалась посреди запроса: сверху ошибка отката транзакции, а причина глубже
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && isConnectionState(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }

    /** 08 обрыв связи, 57P остановка PostgreSQL. Без кода отвечает пул, когда соединение уже закрыто. */
    private static boolean isConnectionState(String state) {
        return state == null || state.startsWith("08") || state.startsWith("57P");
    }
}
