package com.autoxpress.repository;

import com.autoxpress.entity.Supplier;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    List<Supplier> findByActiveTrueOrderByNameAsc();

    /** An empty search text matches everything; status is all, active or inactive. */
    @Query("select s from Supplier s where "
            + "(lower(s.name) like lower(concat('%', :q, '%')) "
            + " or lower(s.country) like lower(concat('%', :q, '%')) "
            + " or lower(coalesce(s.contactPerson, '')) like lower(concat('%', :q, '%'))) "
            + "and (:status = 'all' or (:status = 'active' and s.active = true) "
            + " or (:status = 'inactive' and s.active = false))")
    Page<Supplier> search(@Param("q") String q, @Param("status") String status, Pageable pageable);
}
