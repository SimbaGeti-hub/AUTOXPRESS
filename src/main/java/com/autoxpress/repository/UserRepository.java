package com.autoxpress.repository;

import com.autoxpress.entity.User;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    @Query("select u from User u where "
            + "(lower(u.fullName) like lower(concat('%', :q, '%')) "
            + " or lower(u.username) like lower(concat('%', :q, '%')) "
            + " or lower(coalesce(u.email, '')) like lower(concat('%', :q, '%'))) "
            + "and (:role = 'all' or u.role.name = :role)")
    Page<User> search(@Param("q") String q, @Param("role") String role, Pageable pageable);
}
