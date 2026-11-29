package com.pleysje.service;

import com.pleysje.config.ArsenalProperties;
import com.pleysje.domain.AppSettings;
import com.pleysje.domain.Enums.Role;
import com.pleysje.domain.User;
import com.pleysje.repo.UserRepository;
import com.pleysje.web.ApiException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * First-run setup. As long as no administrator exists, a random setup key is printed to the
 * console (docker logs). Whoever can read the console can create the first admin account.
 */
@Service
public class SetupService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int MAX_FAILURES = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final SettingsService settings;
    private final PasswordEncoder encoder;
    private final ArsenalProperties props;

    private volatile String setupKey;
    private int failures;

    public SetupService(UserRepository users, SettingsService settings, PasswordEncoder encoder,
                        ArsenalProperties props) {
        this.users = users;
        this.settings = settings;
        this.encoder = encoder;
        this.props = props;
    }

    /** The current setup key, or null when setup is done. Only used by the local desktop launcher. */
    public String currentKey() {
        return setupRequired() ? setupKey : null;
    }

    public boolean setupRequired() {
        return users.countByRole(Role.ADMIN) == 0;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (setupRequired()) {
            newKey();
        }
    }

    private synchronized void newKey() {
        String fixed = props.setupKey();
        if (fixed != null && !fixed.isBlank()) {
            if (fixed.replaceAll("[\\s-]", "").length() < 12) {
                throw new IllegalStateException("ARSENAL_SETUP_KEY must have at least 12 characters");
            }
            setupKey = fixed.trim().toUpperCase(Locale.ROOT);
            failures = 0;
            System.out.println("Arsenal first-run setup: using the setup key from ARSENAL_SETUP_KEY. Open "
                    + props.publicUrl().replaceAll("/+$", "") + "/setup");
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 16; i++) {
            if (i > 0 && i % 4 == 0) {
                sb.append('-');
            }
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        setupKey = sb.toString();
        failures = 0;
        // Printed on stdout only (not to the log file) so it shows in the console / `docker logs`.
        String url = props.publicUrl().replaceAll("/+$", "") + "/setup";
        System.out.println("""

                ==================================================================
                  ARSENAL - FIRST RUN SETUP
                  No administrator account exists yet.

                  Open %s and enter this setup key:

                        %s

                  The key stays valid until the administrator account is created.
                  A new key is generated on every restart until then.
                ==================================================================
                """.formatted(url, setupKey));
        System.out.flush();
    }

    public record SetupRequest(String setupKey, String email, String password, String firstName, String lastName,
                               String language, boolean rangeMode, String rangeName) {
    }

    @Transactional
    public synchronized User completeSetup(SetupRequest req) {
        if (!setupRequired()) {
            throw new ApiException(HttpStatus.CONFLICT, "setup_done", "Setup has already been completed");
        }
        if (setupKey == null || req.setupKey() == null || !matches(req.setupKey())) {
            if (++failures >= MAX_FAILURES) {
                newKey();
            }
            throw ApiException.forbidden("setup_key_invalid");
        }
        UserService.validatePassword(req.password());
        String email = UserService.normaliseEmail(req.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.bad("email_taken", "E-mail already in use");
        }
        User u = new User();
        u.email = email;
        u.passwordHash = encoder.encode(req.password());
        u.firstName = UserService.required(req.firstName(), "firstName");
        u.lastName = UserService.required(req.lastName(), "lastName");
        u.language = UserService.language(req.language());
        u.role = Role.ADMIN;
        u.privacyAcceptedAt = Instant.now();
        users.save(u);

        AppSettings s = settings.get();
        s.rangeMode = req.rangeMode();
        if (req.rangeName() != null && !req.rangeName().isBlank()) {
            s.rangeName = req.rangeName().trim();
        }
        settings.save(s);
        setupKey = null;
        System.out.println("Arsenal setup completed: administrator " + email + " created.");
        return u;
    }

    private boolean matches(String given) {
        String a = given.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        String b = setupKey.replace("-", "");
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
