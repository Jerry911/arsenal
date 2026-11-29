package com.pleysje.repo;

import com.pleysje.domain.HouseholdMember;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HouseholdMemberRepository extends JpaRepository<HouseholdMember, Long> {

    List<HouseholdMember> findByOwnerIdOrderByLastNameAscFirstNameAsc(Long ownerId);

    Optional<HouseholdMember> findByIdAndOwnerId(Long id, Long ownerId);

    void deleteByOwnerId(Long ownerId);
}
