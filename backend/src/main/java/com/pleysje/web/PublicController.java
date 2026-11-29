package com.pleysje.web;

import com.pleysje.domain.AppSettings;
import com.pleysje.service.MailService;
import com.pleysje.service.SettingsService;
import com.pleysje.service.SetupService;
import org.springframework.boot.info.BuildProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public")
public class PublicController {

    private final SettingsService settings;
    private final SetupService setup;
    private final MailService mail;
    private final ObjectProvider<BuildProperties> build;

    public PublicController(SettingsService settings, SetupService setup, MailService mail,
                            ObjectProvider<BuildProperties> build) {
        this.settings = settings;
        this.setup = setup;
        this.mail = mail;
        this.build = build;
    }

    public record Info(String name, String version, boolean setupRequired, boolean rangeMode, boolean registrationOpen,
                       String rangeName, String rangeAddress, String rangeEmail, String rangePhone,
                       String privacyContact, int dataRetentionMonths, boolean mailEnabled,
                       boolean noticeboardEnabled) {
    }

    @GetMapping("/info")
    public Info info() {
        AppSettings s = settings.get();
        BuildProperties b = build.getIfAvailable();
        return new Info("Arsenal", b == null ? "dev" : b.getVersion(), setup.setupRequired(), s.rangeMode,
                s.registrationOpen, s.rangeName, s.rangeAddress, s.rangeEmail, s.rangePhone, s.privacyContact,
                s.dataRetentionMonths, mail.enabled(), s.noticeboardEnabled);
    }
}
