package com.pleysje.service;

import com.pleysje.domain.AppSettings;
import com.pleysje.domain.CheckIn;
import com.pleysje.domain.Licence;
import com.pleysje.domain.User;
import com.pleysje.repo.CheckInRepository;
import com.pleysje.repo.LicenceRepository;
import com.pleysje.repo.UserRepository;
import com.pleysje.web.ApiException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Shooting range features: check-in/out, member list, schietregister export, member e-mails. */
@Service
public class RangeService {

    public static final ZoneId ZONE = ZoneId.of("Europe/Brussels");

    private final CheckInRepository checkIns;
    private final UserRepository users;
    private final LicenceRepository licences;
    private final SettingsService settings;
    private final MailService mail;
    private final com.pleysje.repo.ShootingSessionRepository sessions;

    public RangeService(CheckInRepository checkIns, UserRepository users, LicenceRepository licences,
                        SettingsService settings, MailService mail, com.pleysje.repo.ShootingSessionRepository sessions) {
        this.sessions = sessions;
        this.checkIns = checkIns;
        this.users = users;
        this.licences = licences;
        this.settings = settings;
        this.mail = mail;
    }

    public record LicenceInfo(String type, String number, LocalDate expiresOn, boolean valid) {
    }

    public record Member(Long id, String firstName, String lastName, String email, String phone, String mobile,
                         String street, String houseNumber, String box, String postalCode, String city,
                         LocalDate birthDate, boolean rangeEmails, List<LicenceInfo> licences, boolean validLicence,
                         boolean checkedIn, Instant lastVisit) {
    }

    public record Visit(Long id, Long userId, String firstName, String lastName, Instant checkedInAt,
                        Instant checkedOutAt, String lane, String licenceSummary) {
    }

    public record MyStatus(boolean rangeMode, boolean consentGiven, Visit current, List<Visit> recent) {
    }

    AppSettings requireRangeMode() {
        AppSettings s = settings.get();
        if (!s.rangeMode) {
            throw ApiException.forbidden("range_mode_off");
        }
        return s;
    }

    User requireMember(Long userId) {
        User u = users.findById(userId).orElseThrow(ApiException::notFound);
        if (u.rangeSharingAcceptedAt == null) {
            throw new ApiException(HttpStatus.CONFLICT, "range_consent_missing",
                    "The member has not agreed to share their details with the range");
        }
        if (!u.enabled) {
            throw ApiException.forbidden("account_disabled");
        }
        return u;
    }

    // ---- member side ----

    @Transactional(readOnly = true)
    public MyStatus myStatus(Long userId) {
        AppSettings s = settings.get();
        User u = users.findById(userId).orElseThrow(ApiException::notFound);
        Optional<CheckIn> open = checkIns.findFirstByUserIdAndCheckedOutAtIsNullOrderByCheckedInAtDesc(userId);
        List<Visit> recent = checkIns.findByUserIdOrderByCheckedInAtDesc(userId).stream().limit(20)
                .map(c -> visit(c, u)).toList();
        return new MyStatus(s.rangeMode, u.rangeSharingAcceptedAt != null, open.map(c -> visit(c, u)).orElse(null), recent);
    }

    @Transactional
    public Visit checkIn(Long userId, Long staffId, String lane) {
        requireRangeMode();
        User u = requireMember(userId);
        if (checkIns.findFirstByUserIdAndCheckedOutAtIsNullOrderByCheckedInAtDesc(userId).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "already_checked_in", "Already checked in");
        }
        CheckIn c = new CheckIn();
        c.userId = userId;
        c.checkedInAt = Instant.now();
        c.lane = lane == null || lane.isBlank() ? null : lane.trim();
        c.registeredById = staffId;
        c.licenceSummary = bestLicence(userId).map(l -> Texts.licenceName(l.type, "nl")
                + (l.number == null ? "" : " " + l.number)
                + (l.expiresOn == null ? "" : " (geldig tot " + l.expiresOn.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) + ")"))
                .orElse("GEEN GELDIGE LICENTIE");
        CheckIn saved = checkIns.save(c);
        logSession(saved, u, staffId);
        return visit(saved, u);
    }

    /** Every visit becomes an entry in the member's shooting log; signed when staff registered it. */
    private void logSession(CheckIn c, User member, Long staffId) {
        LocalDate day = LocalDate.ofInstant(c.checkedInAt, ZONE);
        com.pleysje.domain.ShootingSession s = new com.pleysje.domain.ShootingSession();
        s.ownerId = member.id;
        s.sessionDate = day;
        s.club = settings.get().rangeName;
        s.checkInId = c.id;
        s.signedBy = staffId == null ? null : signature(staffId);
        sessions.save(s);
    }

    private String signature(Long staffId) {
        String range = settings.get().rangeName;
        String staff = users.findById(staffId).map(User::fullName).orElse("?");
        return range == null ? staff : staff + " (" + range + ")";
    }

    /** Staff confirm (sign) a visit in the member's shooting log. */
    @Transactional
    public void signVisit(Long visitId, Long staffId) {
        sessions.findByCheckInId(visitId).ifPresent(s -> {
            if (s.signedBy == null || s.signedBy.isBlank()) {
                s.signedBy = signature(staffId);
                sessions.save(s);
            }
        });
    }

    @Transactional
    public Visit checkOutUser(Long userId) {
        CheckIn c = checkIns.findFirstByUserIdAndCheckedOutAtIsNullOrderByCheckedInAtDesc(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "not_checked_in", "Not checked in"));
        c.checkedOutAt = Instant.now();
        return visit(checkIns.save(c), users.findById(userId).orElse(null));
    }

    @Transactional
    public Visit checkOutVisit(Long visitId) {
        CheckIn c = checkIns.findById(visitId).orElseThrow(ApiException::notFound);
        if (c.checkedOutAt == null) {
            c.checkedOutAt = Instant.now();
            checkIns.save(c);
        }
        return visit(c, users.findById(c.userId).orElse(null));
    }

    // ---- staff side ----

    @Transactional(readOnly = true)
    public List<Member> members(String q) {
        requireRangeMode();
        List<User> list = (q == null || q.isBlank()) ? users.findAllByOrderByLastNameAscFirstNameAsc() : users.search(q.trim());
        Map<Long, CheckIn> open = checkIns.findByCheckedOutAtIsNullOrderByCheckedInAtAsc().stream()
                .collect(Collectors.toMap(c -> c.userId, Function.identity(), (a, b) -> a));
        return list.stream().filter(u -> u.rangeSharingAcceptedAt != null && u.enabled)
                .map(u -> member(u, open.containsKey(u.id))).toList();
    }

    @Transactional(readOnly = true)
    public List<Visit> present() {
        requireRangeMode();
        return checkIns.findByCheckedOutAtIsNullOrderByCheckedInAtAsc().stream()
                .map(c -> visit(c, users.findById(c.userId).orElse(null))).toList();
    }

    @Transactional(readOnly = true)
    public List<Visit> history(LocalDate from, LocalDate to) {
        requireRangeMode();
        Instant a = from.atStartOfDay(ZONE).toInstant();
        Instant b = to.plusDays(1).atStartOfDay(ZONE).toInstant();
        Map<Long, User> cache = new java.util.HashMap<>();
        return checkIns.findByCheckedInAtBetweenOrderByCheckedInAtDesc(a, b).stream()
                .map(c -> visit(c, cache.computeIfAbsent(c.userId, id -> users.findById(id).orElse(null)))).toList();
    }

    /** Visitor register (schietregister) as CSV, for the range's own administration. */
    @Transactional(readOnly = true)
    public String registerCsv(LocalDate from, LocalDate to) {
        DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZONE);
        StringBuilder sb = new StringBuilder("﻿datum_in;datum_uit;naam;voornaam;geboortedatum;adres;licentie;baan\n");
        Instant a = from.atStartOfDay(ZONE).toInstant();
        Instant b = to.plusDays(1).atStartOfDay(ZONE).toInstant();
        List<CheckIn> rows = checkIns.findByCheckedInAtBetweenOrderByCheckedInAtDesc(a, b).stream()
                .sorted(Comparator.comparing(c -> c.checkedInAt)).toList();
        for (CheckIn c : rows) {
            User u = users.findById(c.userId).orElse(null);
            sb.append(f.format(c.checkedInAt)).append(';')
                    .append(c.checkedOutAt == null ? "" : f.format(c.checkedOutAt)).append(';')
                    .append(csv(u == null ? "" : u.lastName)).append(';')
                    .append(csv(u == null ? "" : u.firstName)).append(';')
                    .append(u == null || u.birthDate == null ? "" : u.birthDate).append(';')
                    .append(csv(u == null ? "" : address(u))).append(';')
                    .append(csv(c.licenceSummary)).append(';')
                    .append(csv(c.lane)).append('\n');
        }
        return sb.toString();
    }

    public record MailResult(int recipients, int sent, boolean mailEnabled) {
    }

    /** audience: ALL (important notice to all members), OPTED_IN (newsletter), PRESENT, EXPIRING */
    @Transactional(readOnly = true)
    public MailResult email(String audience, String subject, String body) {
        AppSettings s = requireRangeMode();
        if (subject == null || subject.isBlank() || body == null || body.isBlank()) {
            throw ApiException.bad("required", "Subject and message are required");
        }
        List<Member> all = members(null);
        LocalDate soon = LocalDate.now(ZONE).plusDays(90);
        List<Member> targets = switch (audience == null ? "OPTED_IN" : audience) {
            case "ALL" -> all;
            case "PRESENT" -> all.stream().filter(Member::checkedIn).toList();
            case "EXPIRING" -> all.stream().filter(m -> m.licences().stream()
                    .anyMatch(l -> l.expiresOn() != null && !l.expiresOn().isAfter(soon))).toList();
            default -> all.stream().filter(Member::rangeEmails).toList();
        };
        if (!mail.enabled()) {
            return new MailResult(targets.size(), 0, false);
        }
        String prefix = s.rangeName == null ? "" : "[" + s.rangeName + "] ";
        int sent = 0;
        for (Member m : targets) {
            String text = "Hallo / Bonjour " + m.firstName() + ",\n\n" + body.trim() + "\n\n-- \n"
                    + (s.rangeName == null ? "" : s.rangeName + "\n") + (s.rangeAddress == null ? "" : s.rangeAddress + "\n");
            if (mail.send(m.email(), prefix + subject.trim(), text, s.rangeEmail)) {
                sent++;
            }
        }
        return new MailResult(targets.size(), sent, true);
    }

    // ---- helpers ----

    Optional<Licence> bestLicence(Long userId) {
        LocalDate today = LocalDate.now(ZONE);
        return licences.findByOwnerIdOrderByExpiresOnAsc(userId).stream()
                .filter(l -> l.type.allowsShooting() && l.isValidOn(today))
                .max(Comparator.comparing((Licence l) -> l.expiresOn == null ? LocalDate.MAX : l.expiresOn));
    }

    Member member(User u, boolean checkedIn) {
        LocalDate today = LocalDate.now(ZONE);
        List<LicenceInfo> info = licences.findByOwnerIdOrderByExpiresOnAsc(u.id).stream()
                .filter(l -> l.type.allowsShooting())
                .map(l -> new LicenceInfo(l.type.name(), l.number, l.expiresOn, l.isValidOn(today))).toList();
        Instant last = checkIns.findByUserIdOrderByCheckedInAtDesc(u.id).stream().findFirst().map(c -> c.checkedInAt).orElse(null);
        return new Member(u.id, u.firstName, u.lastName, u.email, u.phone, u.mobile, u.street, u.houseNumber, u.box,
                u.postalCode, u.city, u.birthDate, u.rangeEmails, info, info.stream().anyMatch(LicenceInfo::valid),
                checkedIn, last);
    }

    static Visit visit(CheckIn c, User u) {
        return new Visit(c.id, c.userId, u == null ? "?" : u.firstName, u == null ? "(verwijderd)" : u.lastName,
                c.checkedInAt, c.checkedOutAt, c.lane, c.licenceSummary);
    }

    static String address(User u) {
        return String.join(" ", nz(u.street), nz(u.houseNumber), u.box == null ? "" : "bus " + u.box, ",",
                nz(u.postalCode), nz(u.city)).replaceAll("\\s+", " ").replace(" ,", ",").trim();
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static String csv(String v) {
        if (v == null) {
            return "";
        }
        String s = v.replace("\"", "\"\"");
        // neutralise spreadsheet formula injection
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) {
            s = "'" + s;
        }
        return s.contains(";") || s.contains("\n") ? "\"" + s + "\"" : s;
    }
}
