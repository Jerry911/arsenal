package com.pleysje.repo;

import com.pleysje.domain.CheckIn;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CheckInRepository extends JpaRepository<CheckIn, Long> {

    Optional<CheckIn> findFirstByUserIdAndCheckedOutAtIsNullOrderByCheckedInAtDesc(Long userId);

    List<CheckIn> findByCheckedOutAtIsNullOrderByCheckedInAtAsc();

    List<CheckIn> findByCheckedInAtBetweenOrderByCheckedInAtDesc(Instant from, Instant to);

    List<CheckIn> findByUserIdOrderByCheckedInAtDesc(Long userId);

    void deleteByUserId(Long userId);

    @Modifying
    @Query("update CheckIn c set c.registeredById = null where c.registeredById = ?1")
    void clearRegisteredBy(Long userId);

    @Modifying
    @Query("delete from CheckIn c where c.checkedInAt < ?1")
    int deleteOlderThan(Instant cutoff);
}
