package com.pleysje.repo;

import com.pleysje.domain.Enums.Role;
import com.pleysje.domain.User;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    long countByRole(Role role);

    List<User> findAllByOrderByLastNameAscFirstNameAsc();

    @Query("""
            select u from User u
            where lower(u.firstName) like lower(concat('%', ?1, '%'))
               or lower(u.lastName) like lower(concat('%', ?1, '%'))
               or lower(u.email) like lower(concat('%', ?1, '%'))
            order by u.lastName, u.firstName""")
    List<User> search(String q);
}
