package com.pleysje.service;

import com.pleysje.domain.AppSettings;
import com.pleysje.domain.Enums.Role;
import com.pleysje.domain.Province;
import com.pleysje.domain.User;
import com.pleysje.repo.CheckInRepository;
import com.pleysje.repo.LicenceRepository;
import com.pleysje.repo.Model4RequestRepository;
import com.pleysje.repo.UserRepository;
import com.pleysje.repo.WeaponRepository;
import com.pleysje.web.ApiException;
import com.pleysje.web.Dtos.Profile;
import com.pleysje.web.Dtos.RegisterRequest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private static final Set<String> LANGUAGES = Set.of("nl", "fr", "en");

    private final UserRepository users;
    private final WeaponRepository weapons;
    private final LicenceRepository licences;
    private final Model4RequestRepository model4;
    private final CheckInRepository checkIns;
    private final PasswordEncoder encoder;
    private final SettingsService settings;

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager em;

    public UserService(UserRepository users, WeaponRepository weapons, LicenceRepository licences,
                       Model4RequestRepository model4, CheckInRepository checkIns, PasswordEncoder encoder,
                       SettingsService settings) {
        this.users = users;
        this.weapons = weapons;
        this.licences = licences;
        this.model4 = model4;
        this.checkIns = checkIns;
        this.encoder = encoder;
        this.settings = settings;
    }

    @Transactional
    public User register(RegisterRequest req) {
        AppSettings s = settings.get();
        if (!s.registrationOpen) {
            throw ApiException.forbidden("registration_closed");
        }
        if (!req.acceptPrivacy()) {
            throw ApiException.bad("privacy_required", "The privacy statement must be accepted");
        }
        if (s.rangeMode && !req.acceptRangeSharing()) {
            throw ApiException.bad("range_sharing_required", "Sharing contact details with the range is required");
        }
        return create(req.email(), req.password(), req.firstName(), req.lastName(), req.language(), Role.USER,
                true, s.rangeMode && req.acceptRangeSharing());
    }

    @Transactional
    public User create(String email, String password, String firstName, String lastName, String language, Role role,
                       boolean privacyAccepted, boolean rangeSharing) {
        validatePassword(password);
        String e = normaliseEmail(email);
        if (users.existsByEmailIgnoreCase(e)) {
            throw ApiException.bad("email_taken", "E-mail already in use");
        }
        User u = new User();
        u.email = e;
        u.passwordHash = encoder.encode(password);
        u.firstName = required(firstName, "firstName");
        u.lastName = required(lastName, "lastName");
        u.language = language(language);
        u.role = role;
        u.country = "België";
        Instant now = Instant.now();
        u.privacyAcceptedAt = privacyAccepted ? now : null;
        u.rangeSharingAcceptedAt = rangeSharing ? now : null;
        return users.save(u);
    }

    @Transactional
    public User updateProfile(Long userId, Profile p) {
        User u = users.findById(userId).orElseThrow(ApiException::notFound);
        String email = normaliseEmail(p.email());
        if (!email.equalsIgnoreCase(u.email) && users.existsByEmailIgnoreCase(email)) {
            throw ApiException.bad("email_taken", "E-mail already in use");
        }
        u.email = email;
        u.firstName = required(p.firstName(), "firstName");
        u.lastName = required(p.lastName(), "lastName");
        u.birthDate = p.birthDate();
        u.birthPlace = blankToNull(p.birthPlace());
        u.nationalNumber = normaliseNationalNumber(p.nationalNumber());
        u.nationality = blankToNull(p.nationality());
        u.profession = blankToNull(p.profession());
        u.phone = blankToNull(p.phone());
        u.mobile = blankToNull(p.mobile());
        u.street = blankToNull(p.street());
        u.houseNumber = blankToNull(p.houseNumber());
        u.box = blankToNull(p.box());
        u.postalCode = blankToNull(p.postalCode());
        u.city = blankToNull(p.city());
        u.country = blankToNull(p.country());
        Province guessed = Province.fromPostalCode(u.postalCode);
        u.province = p.province() != null ? p.province() : guessed;
        u.language = language(p.language());
        u.reminderEmails = p.reminderEmails();
        u.rangeEmails = p.rangeEmails();
        return users.save(u);
    }

    @Transactional
    public void changePassword(Long userId, String current, String next) {
        User u = users.findById(userId).orElseThrow(ApiException::notFound);
        if (!encoder.matches(current, u.passwordHash)) {
            throw ApiException.bad("wrong_password", "Current password is wrong");
        }
        validatePassword(next);
        u.passwordHash = encoder.encode(next);
        users.save(u);
    }

    @Transactional
    public User acceptPrivacy(Long userId) {
        User u = users.findById(userId).orElseThrow(ApiException::notFound);
        u.privacyAcceptedAt = Instant.now();
        return users.save(u);
    }

    @Transactional
    public User setRangeSharing(Long userId, boolean accepted) {
        User u = users.findById(userId).orElseThrow(ApiException::notFound);
        u.rangeSharingAcceptedAt = accepted ? Instant.now() : null;
        if (!accepted) {
            u.rangeEmails = false;
        }
        return users.save(u);
    }

    /** GDPR art. 17: erase the account and everything linked to it. */
    @Transactional
    public void deleteAccount(Long userId, String password, boolean verifyPassword) {
        User u = users.findById(userId).orElseThrow(ApiException::notFound);
        if (verifyPassword && !encoder.matches(password, u.passwordHash)) {
            throw ApiException.bad("wrong_password", "Password is wrong");
        }
        if (u.role == Role.ADMIN && users.countByRole(Role.ADMIN) <= 1) {
            throw new ApiException(HttpStatus.CONFLICT, "last_admin",
                    "The last administrator cannot be deleted. Make someone else administrator first.");
        }
        // community data first (messages and listings may involve other users), then everything owned
        em.createQuery("delete from Message m where m.senderId = :u or m.recipientId = :u").setParameter("u", userId).executeUpdate();
        for (String entity : List.of("Wish", "Attachment", "Listing", "ShootingSession", "Ammo", "ReloadComponent",
                "ReloadRecipe", "HouseholdMember")) {
            em.createQuery("delete from " + entity + " x where x.ownerId = :u").setParameter("u", userId).executeUpdate();
        }
        checkIns.clearRegisteredBy(userId);
        checkIns.deleteByUserId(userId);
        licences.deleteByOwnerId(userId);
        weapons.deleteByOwnerId(userId);
        model4.deleteByOwnerId(userId);
        users.delete(u);
    }

    @Transactional
    public String resetPassword(Long userId) {
        User u = users.findById(userId).orElseThrow(ApiException::notFound);
        String temp = randomPassword();
        u.passwordHash = encoder.encode(temp);
        users.save(u);
        return temp;
    }

    // ---- helpers ----

    public static String generatePassword() {
        return randomPassword();
    }

    static String randomPassword() {
        String chars = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        SecureRandom r = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 14; i++) {
            sb.append(chars.charAt(r.nextInt(chars.length())));
        }
        return sb.toString();
    }

    public static void validatePassword(String pw) {
        if (pw == null || pw.length() < 10 || pw.length() > 128) {
            throw ApiException.bad("password_policy", "Password must be 10 to 128 characters");
        }
    }

    public static String normaliseEmail(String email) {
        if (email == null || !email.trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw ApiException.bad("email_invalid", "Invalid e-mail address");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public static String required(String v, String field) {
        if (v == null || v.isBlank()) {
            throw ApiException.bad("required", field + " is required");
        }
        return v.trim();
    }

    public static String language(String lang) {
        return lang != null && LANGUAGES.contains(lang) ? lang : "nl";
    }

    static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    /** Validates a Belgian national register number (11 digits, modulo 97 check) and formats it. */
    public static String normaliseNationalNumber(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String d = raw.replaceAll("\\D", "");
        if (d.length() != 11) {
            throw ApiException.bad("national_number_invalid", "National register number must have 11 digits");
        }
        long base = Long.parseLong(d.substring(0, 9));
        int check = Integer.parseInt(d.substring(9));
        boolean ok = 97 - (base % 97) == check || 97 - ((2_000_000_000L + base) % 97) == check;
        if (!ok) {
            throw ApiException.bad("national_number_invalid", "National register number check digits are wrong");
        }
        return d.substring(0, 2) + "." + d.substring(2, 4) + "." + d.substring(4, 6) + "-" + d.substring(6, 9)
                + "." + d.substring(9);
    }
}
