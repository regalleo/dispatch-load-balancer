package com.dispatch.loadbalancer.controller;

import com.dispatch.loadbalancer.dto.DispatchDTOs.*;
import com.dispatch.loadbalancer.service.DispatchOptimizerService;
import com.dispatch.loadbalancer.service.OrderService;
import com.dispatch.loadbalancer.service.VehicleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for Dispatch Load Balancer.
 *
 * <ul>
 *   <li>POST /api/dispatch/orders   — Submit delivery orders
 *   <li>POST /api/dispatch/vehicles — Submit fleet details
 *   <li>GET  /api/dispatch/plan     — Retrieve optimized dispatch plan
 * </ul>
 */
@Slf4j
@RestController
@RequestMapping("/api/dispatch")
@RequiredArgsConstructor
public class DispatchController {

    private final OrderService orderService;
    private final VehicleService vehicleService;
    private final DispatchOptimizerService optimizerService;

    /**
     * POST /api/dispatch/orders
     * Accepts and persists a list of delivery orders.
     */
    @PostMapping("/orders")
    public ResponseEntity<SimpleResponse> submitOrders(@Valid @RequestBody OrderRequest request) {
        log.info("Received {} order(s) for submission.", request.getOrders().size());
        SimpleResponse response = orderService.acceptOrders(request);
        return ResponseEntity.ok(response);
    }

    /**
     * POST /api/dispatch/vehicles
     * Accepts and persists a list of vehicles.
     */
    @PostMapping("/vehicles")
    public ResponseEntity<SimpleResponse> submitVehicles(@Valid @RequestBody VehicleRequest request) {
        log.info("Received {} vehicle(s) for submission.", request.getVehicles().size());
        SimpleResponse response = vehicleService.acceptVehicles(request);
        return ResponseEntity.ok(response);
    }

    /**
     * GET /api/dispatch/plan
     * Generates and returns the optimized dispatch plan.
     * The plan is computed fresh on each call.
     */
    @GetMapping("/plan")
    public ResponseEntity<DispatchPlanResponse> getDispatchPlan() {
        log.info("Generating dispatch plan.");
        DispatchPlanResponse plan = optimizerService.generateDispatchPlan();
        return ResponseEntity.ok(plan);
    }
}
