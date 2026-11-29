package com.pleysje.security;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/** Simple brute-force protection: 5 failed logins lock an account (by e-mail) for 15 minutes. */
@Service
public class LoginAttemptService {

    private static final int MAX_ATTEMPTS = 5;
    private static final Duration LOCK = Duration.ofMinutes(15);

    private record Attempts(int count, Instant lockedUntil) {
    }

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    public boolean isLocked(String email) {
        Attempts a = attempts.get(key(email));
        return a != null && a.lockedUntil() != null && a.lockedUntil().isAfter(Instant.now());
    }

    public void failed(String email) {
        attempts.compute(key(email), (k, a) -> {
            int count = (a == null || (a.lockedUntil() != null && a.lockedUntil().isBefore(Instant.now())))
                    ? 1 : a.count() + 1;
            return new Attempts(count, count >= MAX_ATTEMPTS ? Instant.now().plus(LOCK) : null);
        });
    }

    public void succeeded(String email) {
        attempts.remove(key(email));
    }

    private static String key(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
