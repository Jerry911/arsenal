package com.pleysje.web;

import com.pleysje.domain.Weapon;
import com.pleysje.repo.LicenceRepository;
import com.pleysje.repo.WeaponRepository;
import com.pleysje.security.CurrentUser;
import com.pleysje.web.Dtos.WeaponDto;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/weapons")
public class WeaponController {

    private final WeaponRepository weapons;
    private final LicenceRepository licences;
    private final CurrentUser current;

    public WeaponController(WeaponRepository weapons, LicenceRepository licences, CurrentUser current) {
        this.weapons = weapons;
        this.licences = licences;
        this.current = current;
    }

    @GetMapping
    public List<WeaponDto> list() {
        return weapons.findByOwnerIdOrderByMakeAscModelAsc(current.id()).stream().map(WeaponDto::of).toList();
    }

    @GetMapping("/{id}")
    public WeaponDto get(@PathVariable Long id) {
        return WeaponDto.of(weapons.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound));
    }

    @PostMapping
    public WeaponDto create(@Valid @RequestBody WeaponDto dto) {
        Weapon w = new Weapon();
        w.ownerId = current.id();
        dto.applyTo(w);
        return WeaponDto.of(weapons.save(w));
    }

    @PutMapping("/{id}")
    public WeaponDto update(@PathVariable Long id, @Valid @RequestBody WeaponDto dto) {
        Weapon w = weapons.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound);
        dto.applyTo(w);
        return WeaponDto.of(weapons.save(w));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        Weapon w = weapons.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound);
        licences.findByWeaponId(w.id).forEach(l -> {
            l.weaponId = null;
            licences.save(l);
        });
        weapons.delete(w);
        return ResponseEntity.noContent().build();
    }
}
