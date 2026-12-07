package com.autoxpress.repository;

import com.autoxpress.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

    boolean existsBySkuIgnoreCase(String sku);

    boolean existsBySkuIgnoreCaseAndIdNot(String sku, Long id);

    /** category 0 means all categories; status is all, active or inactive. */
    @Query("select p from Product p where "
            + "(lower(p.name) like lower(concat('%', :q, '%')) "
            + " or lower(p.sku) like lower(concat('%', :q, '%')) "
            + " or lower(coalesce(p.brand, '')) like lower(concat('%', :q, '%')) "
            + " or lower(coalesce(p.tireSize, '')) like lower(concat('%', :q, '%'))) "
            + "and (:category = 0 or p.category.id = :category) "
            + "and (:status = 'all' or (:status = 'active' and p.active = true) "
            + " or (:status = 'inactive' and p.active = false))")
    Page<Product> search(@Param("q") String q, @Param("category") Short category,
                         @Param("status") String status, Pageable pageable);
}
