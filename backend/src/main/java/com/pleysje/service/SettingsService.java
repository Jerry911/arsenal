package com.pleysje.service;

import com.pleysje.domain.AppSettings;
import com.pleysje.repo.AppSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SettingsService {

    private final AppSettingsRepository repo;

    public SettingsService(AppSettingsRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public AppSettings get() {
        return repo.findById(AppSettings.SINGLETON_ID).orElseGet(() -> repo.save(new AppSettings()));
    }

    @Transactional
    public AppSettings save(AppSettings s) {
        s.id = AppSettings.SINGLETON_ID;
        return repo.save(s);
    }
}
