package com.pleysje.web;

import com.pleysje.domain.Ammo;
import com.pleysje.domain.ShootingSession;
import com.pleysje.repo.AmmoRepository;
import com.pleysje.repo.ShootingSessionRepository;
import com.pleysje.repo.WeaponRepository;
import com.pleysje.security.CurrentUser;
import com.pleysje.service.ShootingLogService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** The personal shooting log. Sessions registered at an Arsenal range by staff are signed automatically. */
@RestController
public class ShootingLogController {

    private final ShootingSessionRepository sessions;
    private final WeaponRepository weapons;
    private final AmmoRepository ammo;
    private final ShootingLogService service;
    private final CurrentUser current;

    public ShootingLogController(ShootingSessionRepository sessions, WeaponRepository weapons, AmmoRepository ammo,
                                 ShootingLogService service, CurrentUser current) {
        this.sessions = sessions;
        this.weapons = weapons;
        this.ammo = ammo;
        this.service = service;
        this.current = current;
    }

    @GetMapping("/api/log")
    public List<ShootingSession> list() {
        return sessions.findByOwnerIdOrderBySessionDateDesc(current.id());
    }

    @GetMapping("/api/log/summary")
    public ShootingLogService.Summary summary() {
        return service.summary(current.id(), LocalDate.now(com.pleysje.service.RangeService.ZONE));
    }

    /** New session; when rounds and ammunition are given, the rounds are taken out of stock. */
    @PostMapping("/api/log")
    @Transactional
    public ShootingSession create(@RequestBody ShootingSession in) {
        Long me = current.id();
        in.id = null;
        in.ownerId = me;
        in.checkInId = null;
        validate(in, me);
        if (in.ammoId != null && in.rounds != null && in.rounds > 0) {
            Ammo a = ammo.findByIdAndOwnerId(in.ammoId, me).orElseThrow(ApiException::notFound);
            a.quantity = Math.max(0, a.quantity - in.rounds);
            ammo.save(a);
        }
        return sessions.save(in);
    }

    @PutMapping("/api/log/{id}")
    public ShootingSession update(@PathVariable Long id, @RequestBody ShootingSession in) {
        Long me = current.id();
        ShootingSession old = sessions.findByIdAndOwnerId(id, me).orElseThrow(ApiException::notFound);
        in.id = old.id;
        in.ownerId = me;
        in.createdAt = old.createdAt;
        in.checkInId = old.checkInId;
        if (old.checkInId != null) {
            in.signedBy = old.signedBy; // a range signature cannot be changed by the shooter
        }
        validate(in, me);
        return sessions.save(in);
    }

    @DeleteMapping("/api/log/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        sessions.delete(sessions.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound));
        return ResponseEntity.noContent().build();
    }

    private void validate(ShootingSession s, Long me) {
        if (s.sessionDate == null) {
            throw ApiException.bad("required", "Date is required");
        }
        if (s.category != null && !s.category.isBlank()) {
            s.category = s.category.trim().toUpperCase();
            if (!s.category.matches("[A-E]")) {
                throw ApiException.bad("category_invalid", "Category must be A, B, C, D or E");
            }
        } else {
            s.category = null;
        }
        if (s.weaponId != null && weapons.findByIdAndOwnerId(s.weaponId, me).isEmpty()) {
            s.weaponId = null;
        }
        if (s.ammoId != null && ammo.findByIdAndOwnerId(s.ammoId, me).isEmpty()) {
            s.ammoId = null;
        }
    }
}
