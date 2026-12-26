package com.telemedicine.system.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Считает неудачные входы, чтобы пароль нельзя было подобрать перебором.
 * Логин ограничен вместе с адресом: иначе посторонний мог бы закрыть вход чужой учётной записи.
 * Счётчики хранятся в памяти и сбрасываются при перезапуске.
 */
@Component
public class LoginAttempts {

    public static final int MAX_PER_LOGIN = 5;
    /** Ограничивает перебор разных логинов. Больше, чем для одного логина: за одним адресом может быть целая клиника. */
    public static final int MAX_PER_ADDRESS = 50;
    public static final Duration WINDOW = Duration.ofMinutes(15);

    private static final int CLEANUP_SIZE = 10_000;
    private static final int LOGIN_LENGTH = 50;

    private record Counter(int count, Instant until) {
    }

    private final Map<String, Counter> counters = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttempts() {
        this(Clock.systemUTC());
    }

    public LoginAttempts(Clock clock) {
        this.clock = clock;
    }

    /** Засчитывает попытку ещё до проверки пароля: так лимит не обойти одновременными запросами. */
    public void begin(String login, String address) {
        if (counters.size() > CLEANUP_SIZE) {
            counters.values().removeIf(this::isOver);
        }
        if (!take(address, MAX_PER_ADDRESS)) {
            throw new TooManyAttemptsException();
        }
        if (!take(key(login, address), MAX_PER_LOGIN)) {
            giveBack(address);
            throw new TooManyAttemptsException();
        }
    }

    public void succeeded(String login, String address) {
        counters.remove(key(login, address));
        giveBack(address);
    }

    /** Пароль не проверялся, например база недоступна: попытка не считается. */
    public void notChecked(String login, String address) {
        giveBack(key(login, address));
        giveBack(address);
    }

    private boolean take(String key, int max) {
        Counter counter = counters.compute(key, (k, old) -> old == null || isOver(old)
                ? new Counter(1, clock.instant().plus(WINDOW))
                : new Counter(Math.min(old.count() + 1, max + 1), old.until()));
        return counter.count() <= max;
    }

    private void giveBack(String key) {
        counters.computeIfPresent(key, (k, old) -> old.count() <= 1 ? null : new Counter(old.count() - 1, old.until()));
    }

    private boolean isOver(Counter counter) {
        return !clock.instant().isBefore(counter.until());
    }

    private static String key(String login, String address) {
        return address + " " + (login.length() > LOGIN_LENGTH ? login.substring(0, LOGIN_LENGTH) : login);
    }
}
