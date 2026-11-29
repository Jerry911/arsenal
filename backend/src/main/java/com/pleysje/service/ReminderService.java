package com.pleysje.service;

import com.pleysje.config.ArsenalProperties;
import com.pleysje.domain.AppSettings;
import com.pleysje.domain.Licence;
import com.pleysje.domain.User;
import com.pleysje.repo.CheckInRepository;
import com.pleysje.repo.LicenceRepository;
import com.pleysje.repo.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Daily jobs: expiry reminders and deletion of old check-in records. */
@Service
public class ReminderService {

    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);

    private final LicenceRepository licences;
    private final UserRepository users;
    private final CheckInRepository checkIns;
    private final MailService mail;
    private final SettingsService settings;
    private final ArsenalProperties props;

    public ReminderService(LicenceRepository licences, UserRepository users, CheckInRepository checkIns,
                           MailService mail, SettingsService settings, ArsenalProperties props) {
        this.licences = licences;
        this.users = users;
        this.checkIns = checkIns;
        this.mail = mail;
        this.settings = settings;
        this.props = props;
    }

    @Scheduled(cron = "0 0 8 * * *", zone = "Europe/Brussels")
    @Transactional
    public void sendExpiryReminders() {
        if (!mail.enabled()) {
            return;
        }
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Brussels"));
        int maxDays = props.reminderDays().stream().max(Comparator.naturalOrder()).orElse(90);
        List<Licence> due = licences.findByExpiresOnBetween(today, today.plusDays(maxDays));
        for (Licence l : due) {
            long left = ChronoUnit.DAYS.between(today, l.expiresOn);
            // the smallest configured threshold we have passed
            Integer stage = props.reminderDays().stream().filter(d -> left <= d).min(Comparator.naturalOrder()).orElse(null);
            if (stage == null || (l.lastReminderDays != null && l.lastReminderDays <= stage)) {
                continue;
            }
            User u = users.findById(l.ownerId).orElse(null);
            if (u == null || !u.reminderEmails || !u.enabled) {
                continue;
            }
            if (mail.send(u.email, Texts.reminderSubject(u.language, l, left), Texts.reminderBody(u, l, left,
                    props.publicUrl()), null)) {
                l.lastReminderDays = stage;
                licences.save(l);
            }
        }
    }

    @Scheduled(cron = "0 30 3 * * *", zone = "Europe/Brussels")
    @Transactional
    public void purgeOldCheckIns() {
        AppSettings s = settings.get();
        if (s.dataRetentionMonths <= 0) {
            return;
        }
        Instant cutoff = LocalDate.now().minusMonths(s.dataRetentionMonths).atStartOfDay(ZoneId.of("UTC")).toInstant();
        int n = checkIns.deleteOlderThan(cutoff);
        if (n > 0) {
            log.info("Deleted {} check-in records older than {} months", n, s.dataRetentionMonths);
        }
    }
}
