package com.pleysje.repo;

import com.pleysje.domain.ReloadRecipe;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReloadRecipeRepository extends JpaRepository<ReloadRecipe, Long> {

    List<ReloadRecipe> findByOwnerIdOrderByCalibreAscNameAsc(Long ownerId);

    Optional<ReloadRecipe> findByIdAndOwnerId(Long id, Long ownerId);

    void deleteByOwnerId(Long ownerId);
}
