package com.pleysje.web;

import com.pleysje.domain.Licence;
import com.pleysje.repo.LicenceRepository;
import com.pleysje.repo.WeaponRepository;
import com.pleysje.security.CurrentUser;
import com.pleysje.web.Dtos.LicenceDto;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/licences")
public class LicenceController {

    private final LicenceRepository licences;
    private final WeaponRepository weapons;
    private final CurrentUser current;

    public LicenceController(LicenceRepository licences, WeaponRepository weapons, CurrentUser current) {
        this.licences = licences;
        this.weapons = weapons;
        this.current = current;
    }

    @GetMapping
    public List<LicenceDto> list() {
        return licences.findByOwnerIdOrderByExpiresOnAsc(current.id()).stream().map(LicenceDto::of).toList();
    }

    @PostMapping
    public LicenceDto create(@Valid @RequestBody LicenceDto dto) {
        checkWeapon(dto.weaponId());
        Licence l = new Licence();
        l.ownerId = current.id();
        dto.applyTo(l);
        return LicenceDto.of(licences.save(l));
    }

    @PutMapping("/{id}")
    public LicenceDto update(@PathVariable Long id, @Valid @RequestBody LicenceDto dto) {
        checkWeapon(dto.weaponId());
        Licence l = licences.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound);
        dto.applyTo(l);
        return LicenceDto.of(licences.save(l));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        licences.delete(licences.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound));
        return ResponseEntity.noContent().build();
    }

    private void checkWeapon(Long weaponId) {
        if (weaponId != null && weapons.findByIdAndOwnerId(weaponId, current.id()).isEmpty()) {
            throw ApiException.bad("weapon_invalid", "Unknown weapon");
        }
    }
}
