package com.pleysje.repo;

import com.pleysje.domain.ShootingSession;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShootingSessionRepository extends JpaRepository<ShootingSession, Long> {

    List<ShootingSession> findByOwnerIdOrderBySessionDateDesc(Long ownerId);

    Optional<ShootingSession> findByIdAndOwnerId(Long id, Long ownerId);

    Optional<ShootingSession> findByCheckInId(Long checkInId);

    void deleteByOwnerId(Long ownerId);
}
