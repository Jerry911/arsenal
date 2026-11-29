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
    private final com.pleysje.repo.AttachmentRepository attachments;
    private final com.pleysje.service.ImportService importer;

    public WeaponController(WeaponRepository weapons, LicenceRepository licences, CurrentUser current,
                            com.pleysje.repo.AttachmentRepository attachments, com.pleysje.service.ImportService importer) {
        this.importer = importer;
        this.weapons = weapons;
        this.licences = licences;
        this.current = current;
        this.attachments = attachments;
    }

    @GetMapping
    public List<WeaponDto> list() {
        Long me = current.id();
        java.util.Map<Long, Long> photo = new java.util.HashMap<>();
        for (Object[] row : attachments.firstPhotoPerWeapon(me)) {
            photo.put((Long) row[0], (Long) row[1]);
        }
        return weapons.findByOwnerIdOrderByMakeAscModelAsc(me).stream().map(w -> WeaponDto.of(w, photo.get(w.id))).toList();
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

    /** Reads an Excel or CSV weapon list and shows what would be imported. */
    @PostMapping(value = "/import/preview", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public com.pleysje.service.ImportService.Preview importPreview(
            @org.springframework.web.bind.annotation.RequestParam("file") org.springframework.web.multipart.MultipartFile file)
            throws java.io.IOException {
        current.id();
        return importer.preview(file.getBytes(), file.getOriginalFilename());
    }

    @PostMapping("/import")
    @Transactional
    public java.util.Map<String, Integer> importWeapons(@RequestBody List<@Valid WeaponDto> rows) {
        Long me = current.id();
        if (rows.size() > 1000) {
            throw ApiException.bad("import_too_large", "At most 1000 weapons per import");
        }
        for (WeaponDto dto : rows) {
            Weapon w = new Weapon();
            w.ownerId = me;
            dto.applyTo(w);
            weapons.save(w);
        }
        return java.util.Map.of("imported", rows.size());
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
