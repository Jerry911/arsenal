package com.pleysje.repo;

import com.pleysje.domain.Licence;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LicenceRepository extends JpaRepository<Licence, Long> {

    List<Licence> findByOwnerIdOrderByExpiresOnAsc(Long ownerId);

    Optional<Licence> findByIdAndOwnerId(Long id, Long ownerId);

    List<Licence> findByExpiresOnBetween(LocalDate from, LocalDate to);

    List<Licence> findByWeaponId(Long weaponId);

    void deleteByOwnerId(Long ownerId);
}
