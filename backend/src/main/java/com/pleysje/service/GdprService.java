package com.pleysje.service;

import com.pleysje.domain.AppSettings;
import com.pleysje.domain.User;
import com.pleysje.repo.CheckInRepository;
import com.pleysje.repo.LicenceRepository;
import com.pleysje.repo.Model4RequestRepository;
import com.pleysje.repo.UserRepository;
import com.pleysje.repo.WeaponRepository;
import com.pleysje.web.ApiException;
import com.pleysje.web.Dtos.LicenceDto;
import com.pleysje.web.Dtos.Profile;
import com.pleysje.web.Dtos.WeaponDto;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** GDPR art. 15 and 20: everything stored about a user, in a portable (JSON) format. */
@Service
public class GdprService {

    private final UserRepository users;
    private final WeaponRepository weapons;
    private final LicenceRepository licences;
    private final Model4RequestRepository model4;
    private final CheckInRepository checkIns;
    private final SettingsService settings;
    private final JsonMapper json;

    public GdprService(UserRepository users, WeaponRepository weapons, LicenceRepository licences,
                       Model4RequestRepository model4, CheckInRepository checkIns, SettingsService settings,
                       JsonMapper json) {
        this.users = users;
        this.weapons = weapons;
        this.licences = licences;
        this.model4 = model4;
        this.checkIns = checkIns;
        this.settings = settings;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> export(Long userId) {
        User u = users.findById(userId).orElseThrow(ApiException::notFound);
        AppSettings s = settings.get();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("exportedAt", Instant.now());
        out.put("format", "arsenal-export-v1");
        Map<String, Object> controller = new LinkedHashMap<>();
        controller.put("name", s.rangeName);
        controller.put("contact", s.privacyContact != null ? s.privacyContact : s.rangeEmail);
        out.put("controller", controller);
        out.put("profile", Profile.of(u));
        out.put("weapons", weapons.findByOwnerIdOrderByMakeAscModelAsc(userId).stream().map(WeaponDto::of).toList());
        out.put("licences", licences.findByOwnerIdOrderByExpiresOnAsc(userId).stream().map(LicenceDto::of).toList());
        out.put("model4Requests", model4.findByOwnerIdOrderByCreatedAtDesc(userId).stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.id);
            m.put("province", r.province);
            m.put("reason", r.reason);
            m.put("status", r.status);
            m.put("createdAt", r.createdAt);
            m.put("details", json.readTree(r.payloadJson));
            return m;
        }).toList());
        out.put("checkIns", checkIns.findByUserIdOrderByCheckedInAtDesc(userId).stream().map(c -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("checkedInAt", c.checkedInAt);
            m.put("checkedOutAt", c.checkedOutAt);
            m.put("lane", c.lane);
            m.put("licenceShown", c.licenceSummary);
            return m;
        }).toList());
        out.put("lastLoginAt", u.lastLoginAt);
        out.put("security", List.of("Password stored as bcrypt hash (not exported)",
                "National register number and serial numbers are encrypted at rest (AES-256-GCM)"));
        return out;
    }
}
