package com.autoxpress.repository;

import com.autoxpress.entity.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    @Query("select c from Customer c where "
            + "(lower(c.name) like lower(concat('%', :q, '%')) "
            + " or c.phone like concat('%', :q, '%') "
            + " or lower(coalesce(c.contactPerson, '')) like lower(concat('%', :q, '%'))) "
            + "and (:type = 'all' or c.customerType = :type) "
            + "and (:status = 'all' or (:status = 'active' and c.active = true) "
            + " or (:status = 'inactive' and c.active = false))")
    Page<Customer> search(@Param("q") String q, @Param("type") String type,
                          @Param("status") String status, Pageable pageable);
}
