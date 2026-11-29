package com.pleysje.web;

import com.pleysje.domain.Enums.WeaponStatus;
import com.pleysje.repo.LicenceRepository;
import com.pleysje.repo.WeaponRepository;
import com.pleysje.security.CurrentUser;
import com.pleysje.service.Model4Service;
import com.pleysje.web.Dtos.LicenceDto;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DashboardController {

    private final WeaponRepository weapons;
    private final LicenceRepository licences;
    private final CurrentUser current;

    public DashboardController(WeaponRepository weapons, LicenceRepository licences, CurrentUser current) {
        this.weapons = weapons;
        this.licences = licences;
        this.current = current;
    }

    @GetMapping("/api/dashboard")
    public Map<String, Object> dashboard() {
        Long id = current.id();
        var ws = weapons.findByOwnerIdOrderByMakeAscModelAsc(id);
        List<LicenceDto> ls = licences.findByOwnerIdOrderByExpiresOnAsc(id).stream().map(LicenceDto::of).toList();
        return Map.of(
                "weaponsOwned", ws.stream().filter(w -> w.status == WeaponStatus.OWNED).count(),
                "weaponsApplied", ws.stream().filter(w -> w.status == WeaponStatus.APPLIED || w.status == WeaponStatus.PLANNED).count(),
                "licences", ls.size(),
                "attention", ls.stream().filter(l -> !"VALID".equals(l.state())).toList(),
                "missingForModel4", Model4Service.missingProfileFields(current.user()));
    }
}
