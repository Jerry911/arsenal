package com.pleysje.service;

import com.pleysje.domain.Enums.LicenceType;
import com.pleysje.domain.Licence;
import com.pleysje.domain.ShootingSession;
import com.pleysje.repo.LicenceRepository;
import com.pleysje.repo.ShootingSessionRepository;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The shooting log (sportschuttersboekje) and the yearly validation rules of the Flemish sport shooter licence:
 * at least 12 sessions in the licence year, spread over at least 2 quarters, counted from the anniversary of the
 * licence; one valid session per day; only signed sessions in a category of the licence count.
 */
@Service
public class ShootingLogService {

    public static final int REQUIRED_SESSIONS = 12;
    public static final int REQUIRED_QUARTERS = 2;

    private final ShootingSessionRepository sessions;
    private final LicenceRepository licences;

    public ShootingLogService(ShootingSessionRepository sessions, LicenceRepository licences) {
        this.sessions = sessions;
        this.licences = licences;
    }

    public record Summary(String licenceNumber, String categories, LocalDate periodStart, LocalDate periodEnd,
                          int validSessions, int requiredSessions, int quarters, int requiredQuarters, boolean ok,
                          int unsigned, Map<String, Integer> perCategory, LocalDate renewalFrom, LocalDate renewalUntil,
                          boolean anniversaryKnown) {
    }

    @Transactional(readOnly = true)
    public Summary summary(Long userId, LocalDate today) {
        Licence ssl = licences.findByOwnerIdOrderByExpiresOnAsc(userId).stream()
                .filter(l -> l.type == LicenceType.SPORT_SHOOTER_LICENCE || l.type == LicenceType.PROVISIONAL_SPORT_SHOOTER_LICENCE)
                .max(Comparator.comparing((Licence l) -> l.type == LicenceType.SPORT_SHOOTER_LICENCE ? 1 : 0)
                        .thenComparing(l -> l.issuedOn == null ? LocalDate.MIN : l.issuedOn))
                .orElse(null);
        LocalDate start;
        boolean anniversaryKnown = ssl != null && ssl.issuedOn != null;
        if (anniversaryKnown) {
            long years = Math.max(0, ChronoUnit.YEARS.between(ssl.issuedOn, today));
            start = ssl.issuedOn.plusYears(years);
            if (start.isAfter(today)) {
                start = start.minusYears(1);
            }
        } else {
            start = today.withDayOfYear(1);
        }
        LocalDate end = start.plusYears(1).minusDays(1);
        Set<String> cats = ssl == null || ssl.categories == null || ssl.categories.isBlank() ? Set.of()
                : Arrays.stream(ssl.categories.split(",")).map(String::trim).collect(Collectors.toSet());

        final LocalDate from = start;
        List<ShootingSession> inPeriod = sessions.findByOwnerIdOrderBySessionDateDesc(userId).stream()
                .filter(s -> !s.sessionDate.isBefore(from) && !s.sessionDate.isAfter(end)).toList();
        int unsigned = (int) inPeriod.stream().filter(s -> s.signedBy == null || s.signedBy.isBlank()).count();
        List<ShootingSession> valid = inPeriod.stream()
                .filter(s -> s.signedBy != null && !s.signedBy.isBlank())
                .filter(s -> cats.isEmpty() || s.category == null || cats.contains(s.category))
                .toList();
        // one valid session per day
        Map<LocalDate, ShootingSession> perDay = new TreeMap<>();
        valid.forEach(s -> perDay.putIfAbsent(s.sessionDate, s));
        Set<Long> quarters = perDay.keySet().stream().map(d -> ChronoUnit.MONTHS.between(from, d) / 3).collect(Collectors.toSet());
        Map<String, Integer> perCategory = new TreeMap<>();
        perDay.values().forEach(s -> perCategory.merge(s.category == null ? "?" : s.category, 1, Integer::sum));
        boolean ok = perDay.size() >= REQUIRED_SESSIONS && quarters.size() >= REQUIRED_QUARTERS;
        LocalDate next = end.plusDays(1);
        return new Summary(ssl == null ? null : ssl.number, ssl == null ? null : ssl.categories, start, end, perDay.size(),
                REQUIRED_SESSIONS, quarters.size(), REQUIRED_QUARTERS, ok, unsigned, perCategory,
                anniversaryKnown ? next.minusMonths(2) : null, anniversaryKnown ? next.minusMonths(1) : null, anniversaryKnown);
    }
}
