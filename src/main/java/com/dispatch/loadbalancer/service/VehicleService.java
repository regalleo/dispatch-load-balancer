package com.dispatch.loadbalancer.service;

import com.dispatch.loadbalancer.dto.DispatchDTOs.*;
import com.dispatch.loadbalancer.model.Vehicle;
import com.dispatch.loadbalancer.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VehicleService {

    private final VehicleRepository vehicleRepository;

    /**
     * Accepts a list of vehicles and persists them using upsert semantics.
     * If a vehicle with the same vehicleId already exists, it is updated.
     */
    @Transactional
    public SimpleResponse acceptVehicles(VehicleRequest request) {
        List<Vehicle> entities = request.getVehicles()
                .stream()
                .map(this::mapToEntity)
                .collect(Collectors.toList());

        // saveAll: INSERT or UPDATE by primary key (upsert)
        vehicleRepository.saveAll(entities);

        log.info("Accepted and persisted {} vehicles.", entities.size());

        return SimpleResponse.builder()
                .message("Vehicle details accepted.")
                .status("success")
                .build();
    }

    /**
     * Returns all vehicles from the database.
     */
    public List<Vehicle> getAllVehicles() {
        return vehicleRepository.findAll();
    }

    /**
     * Returns true if there are any vehicles stored.
     */
    public boolean hasVehicles() {
        return vehicleRepository.count() > 0;
    }

    // ─── Mapper ───────────────────────────────────────────────────────────────

    private Vehicle mapToEntity(VehicleItem item) {
        return Vehicle.builder()
                .vehicleId(item.getVehicleId())
                .capacity(item.getCapacity())
                .currentLatitude(item.getCurrentLatitude())
                .currentLongitude(item.getCurrentLongitude())
                .currentAddress(item.getCurrentAddress())
                .build();
    }
}
