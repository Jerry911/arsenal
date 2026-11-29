package com.pleysje.repo;

import com.pleysje.domain.Weapon;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WeaponRepository extends JpaRepository<Weapon, Long> {

    List<Weapon> findByOwnerIdOrderByMakeAscModelAsc(Long ownerId);

    Optional<Weapon> findByIdAndOwnerId(Long id, Long ownerId);

    void deleteByOwnerId(Long ownerId);
}
