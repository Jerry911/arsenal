package com.pleysje.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.pleysje.domain.Enums.LicenceType;
import com.pleysje.domain.Licence;
import com.pleysje.web.Dtos.LicenceDto;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class DtosTest {

    static Licence licence(LocalDate expires) {
        Licence l = new Licence();
        l.type = LicenceType.SPORT_SHOOTER_LICENCE;
        l.expiresOn = expires;
        return l;
    }

    @Test
    void licenceStateFollowsTheExpiryDate() {
        LocalDate today = LocalDate.now();
        assertThat(LicenceDto.of(licence(today.plusDays(200))).state()).isEqualTo("VALID");
        assertThat(LicenceDto.of(licence(today.plusDays(90))).state()).isEqualTo("EXPIRING");
        assertThat(LicenceDto.of(licence(today.minusDays(1))).state()).isEqualTo("EXPIRED");
        assertThat(LicenceDto.of(licence(null)).state()).isEqualTo("VALID");
        assertThat(LicenceDto.of(licence(today.plusDays(10))).daysLeft()).isEqualTo(10);
    }

    @Test
    void categoriesAreNormalisedAndRenewalResetsReminders() {
        Licence l = licence(LocalDate.of(2027, 1, 1));
        l.lastReminderDays = 30;
        new LicenceDto(null, LicenceType.SPORT_SHOOTER_LICENCE, "X", null, null, LocalDate.of(2030, 1, 1), null, null, null, null,
                "d, b,x,B").applyTo(l);
        assertThat(l.categories).isEqualTo("B,D");
        assertThat(l.lastReminderDays).isNull();

        l.lastReminderDays = 7;
        new LicenceDto(null, LicenceType.SPORT_SHOOTER_LICENCE, "X", null, null, LocalDate.of(2030, 1, 1), null, null, null, null,
                null).applyTo(l);
        assertThat(l.lastReminderDays).isEqualTo(7);
        assertThat(l.categories).isNull();
    }
}
