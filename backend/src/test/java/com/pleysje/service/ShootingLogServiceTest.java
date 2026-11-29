package com.pleysje.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pleysje.domain.Enums.LicenceType;
import com.pleysje.domain.Licence;
import com.pleysje.domain.ShootingSession;
import com.pleysje.repo.LicenceRepository;
import com.pleysje.repo.ShootingSessionRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ShootingLogServiceTest {

    static final LocalDate TODAY = LocalDate.of(2026, 11, 29);

    ShootingSessionRepository sessions = mock(ShootingSessionRepository.class);
    LicenceRepository licences = mock(LicenceRepository.class);
    ShootingLogService service = new ShootingLogService(sessions, licences);
    List<ShootingSession> log = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(sessions.findByOwnerIdOrderBySessionDateDesc(1L)).thenReturn(log);
    }

    void licence(LocalDate issued, String categories) {
        Licence l = new Licence();
        l.type = LicenceType.SPORT_SHOOTER_LICENCE;
        l.issuedOn = issued;
        l.expiresOn = issued.plusYears(3);
        l.categories = categories;
        l.number = "VSL-1";
        when(licences.findByOwnerIdOrderByExpiresOnAsc(1L)).thenReturn(List.of(l));
    }

    void session(String date, String category, String signedBy) {
        ShootingSession s = new ShootingSession();
        s.sessionDate = LocalDate.parse(date);
        s.category = category;
        s.signedBy = signedBy;
        log.add(s);
    }

    @Test
    void periodStartsOnTheLicenceAnniversary() {
        licence(LocalDate.of(2024, 3, 1), "B");
        var s = service.summary(1L, TODAY);
        assertThat(s.periodStart()).isEqualTo(LocalDate.of(2026, 3, 1));
        assertThat(s.periodEnd()).isEqualTo(LocalDate.of(2027, 2, 28));
        assertThat(s.renewalFrom()).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(s.renewalUntil()).isEqualTo(LocalDate.of(2027, 2, 1));
        assertThat(s.anniversaryKnown()).isTrue();
    }

    @Test
    void twelveSignedSessionsInTwoQuartersAreEnough() {
        licence(LocalDate.of(2024, 3, 1), "B");
        for (int i = 0; i < 6; i++) {
            session("2026-03-%02d".formatted(2 + i), "B", "club");
            session("2026-07-%02d".formatted(2 + i), "B", "club");
        }
        var s = service.summary(1L, TODAY);
        assertThat(s.validSessions()).isEqualTo(12);
        assertThat(s.quarters()).isEqualTo(2);
        assertThat(s.ok()).isTrue();
    }

    @Test
    void twelveSessionsInOneQuarterAreNotEnough() {
        licence(LocalDate.of(2024, 3, 1), "B");
        for (int i = 0; i < 12; i++) {
            session("2026-04-%02d".formatted(1 + i), "B", "club");
        }
        var s = service.summary(1L, TODAY);
        assertThat(s.validSessions()).isEqualTo(12);
        assertThat(s.quarters()).isEqualTo(1);
        assertThat(s.ok()).isFalse();
    }

    @Test
    void onlyOneSessionPerDayAndOnlySignedOnesCount() {
        licence(LocalDate.of(2024, 3, 1), "B,D");
        session("2026-05-01", "B", "club");
        session("2026-05-01", "D", "club");
        session("2026-05-02", "B", null);
        session("2026-05-03", "B", " ");
        var s = service.summary(1L, TODAY);
        assertThat(s.validSessions()).isEqualTo(1);
        assertThat(s.unsigned()).isEqualTo(2);
    }

    @Test
    void sessionsInOtherCategoriesOrOutsideThePeriodDoNotCount() {
        licence(LocalDate.of(2024, 3, 1), "B");
        session("2026-05-01", "D", "club");
        session("2026-02-28", "B", "club");
        session("2026-05-02", "B", "club");
        session("2026-05-03", null, "club");
        var s = service.summary(1L, TODAY);
        assertThat(s.validSessions()).isEqualTo(2);
        assertThat(s.perCategory()).containsEntry("B", 1).containsEntry("?", 1);
    }

    @Test
    void withoutLicenceTheCalendarYearIsUsed() {
        when(licences.findByOwnerIdOrderByExpiresOnAsc(1L)).thenReturn(List.of());
        var s = service.summary(1L, TODAY);
        assertThat(s.periodStart()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(s.anniversaryKnown()).isFalse();
        assertThat(s.renewalFrom()).isNull();
    }

    @Test
    void beforeThisYearsAnniversaryThePreviousYearIsUsed() {
        licence(LocalDate.of(2024, 12, 15), "B");
        var s = service.summary(1L, TODAY);
        assertThat(s.periodStart()).isEqualTo(LocalDate.of(2025, 12, 15));
    }
}
