package com.autoxpress.repository;

import com.autoxpress.entity.Vehicle;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    List<Vehicle> findByCustomerIdOrderByPlateNoAsc(Long customerId);

    boolean existsByPlateNoIgnoreCase(String plateNo);
}
