package com.pleysje.repo;

import com.pleysje.domain.Ammo;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AmmoRepository extends JpaRepository<Ammo, Long> {

    List<Ammo> findByOwnerIdOrderByCalibreAscBrandAsc(Long ownerId);

    Optional<Ammo> findByIdAndOwnerId(Long id, Long ownerId);

    void deleteByOwnerId(Long ownerId);
}
