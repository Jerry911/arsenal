package com.pleysje.repo;

import com.pleysje.domain.Wish;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WishRepository extends JpaRepository<Wish, Long> {

    List<Wish> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    Optional<Wish> findByIdAndOwnerId(Long id, Long ownerId);

    void deleteByOwnerId(Long ownerId);
}
