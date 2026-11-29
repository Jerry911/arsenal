package com.pleysje.repo;

import com.pleysje.domain.Model4Request;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface Model4RequestRepository extends JpaRepository<Model4Request, Long> {

    List<Model4Request> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    Optional<Model4Request> findByIdAndOwnerId(Long id, Long ownerId);

    void deleteByOwnerId(Long ownerId);
}
