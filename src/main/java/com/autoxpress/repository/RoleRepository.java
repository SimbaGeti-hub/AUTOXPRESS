package com.autoxpress.repository;

import com.autoxpress.entity.Role;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, Short> {

    Optional<Role> findByName(String name);

    List<Role> findAllByOrderByNameAsc();
}
