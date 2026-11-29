package com.pleysje.repo;

import com.pleysje.domain.ReloadComponent;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReloadComponentRepository extends JpaRepository<ReloadComponent, Long> {

    List<ReloadComponent> findByOwnerIdOrderByTypeAscNameAsc(Long ownerId);

    Optional<ReloadComponent> findByIdAndOwnerId(Long id, Long ownerId);

    void deleteByOwnerId(Long ownerId);
}
