package com.dispatch.loadbalancer.repository;

import com.dispatch.loadbalancer.model.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, String> {
    // JpaRepository provides: findAll, findById, save (upsert), deleteById, count, etc.
    // saveAll performs batch upsert (insert or update by primary key)
}
