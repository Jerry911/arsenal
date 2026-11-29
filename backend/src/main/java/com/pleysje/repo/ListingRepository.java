package com.pleysje.repo;

import com.pleysje.domain.Enums.ListingStatus;
import com.pleysje.domain.Listing;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ListingRepository extends JpaRepository<Listing, Long> {

    List<Listing> findByStatusInOrderByCreatedAtDesc(List<ListingStatus> statuses);

    List<Listing> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    Optional<Listing> findByIdAndOwnerId(Long id, Long ownerId);

    void deleteByOwnerId(Long ownerId);
}
