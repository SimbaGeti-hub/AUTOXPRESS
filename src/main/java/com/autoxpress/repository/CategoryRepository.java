package com.autoxpress.repository;

import com.autoxpress.entity.Category;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Short> {

    List<Category> findAllByOrderByNameAsc();
}
