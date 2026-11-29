package com.pleysje.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pleysje.config.ArsenalProperties;
import com.pleysje.domain.Enums.LicenceType;
import com.pleysje.domain.Licence;
import com.pleysje.domain.User;
import com.pleysje.repo.CheckInRepository;
import com.pleysje.repo.LicenceRepository;
import com.pleysje.repo.UserRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ReminderServiceTest {

    LicenceRepository licences = mock(LicenceRepository.class);
    UserRepository users = mock(UserRepository.class);
    MailService mail = mock(MailService.class);
    ReminderService service = new ReminderService(licences, users, mock(CheckInRepository.class), mail,
            mock(SettingsService.class), new ArsenalProperties("/tmp", null, "http://x", "a@b", List.of(90, 30, 7), false, null));

    Licence licence(int daysLeft) {
        Licence l = new Licence();
        l.id = 5L;
        l.ownerId = 1L;
        l.type = LicenceType.SPORT_SHOOTER_LICENCE;
        l.number = "VSL-9";
        l.expiresOn = LocalDate.now(ZoneId.of("Europe/Brussels")).plusDays(daysLeft);
        when(licences.findByExpiresOnBetween(any(), any())).thenReturn(List.of(l));
        return l;
    }

    void user(boolean reminders) {
        User u = new User();
        u.id = 1L;
        u.email = "u@example.be";
        u.firstName = "Ton";
        u.language = "nl";
        u.enabled = true;
        u.reminderEmails = reminders;
        when(users.findById(1L)).thenReturn(Optional.of(u));
    }

    @Test
    void sendsEachStageOnce() {
        when(mail.enabled()).thenReturn(true);
        when(mail.send(anyString(), anyString(), anyString(), any())).thenReturn(true);
        user(true);
        Licence l = licence(80);
        service.sendExpiryReminders();
        service.sendExpiryReminders();
        verify(mail, times(1)).send(eq("u@example.be"), contains("vervalt over 80 dagen"), contains("VSL-9"), any());
        org.assertj.core.api.Assertions.assertThat(l.lastReminderDays).isEqualTo(90);

        l.expiresOn = LocalDate.now(ZoneId.of("Europe/Brussels")).plusDays(20);
        service.sendExpiryReminders();
        verify(mail, times(2)).send(anyString(), anyString(), anyString(), any());
        org.assertj.core.api.Assertions.assertThat(l.lastReminderDays).isEqualTo(30);
    }

    @Test
    void respectsTheUsersChoice() {
        when(mail.enabled()).thenReturn(true);
        user(false);
        licence(5);
        service.sendExpiryReminders();
        verify(mail, never()).send(anyString(), anyString(), anyString(), any());
    }

    @Test
    void doesNothingWithoutMail() {
        when(mail.enabled()).thenReturn(false);
        service.sendExpiryReminders();
        verify(licences, never()).findByExpiresOnBetween(any(), any());
    }
}
