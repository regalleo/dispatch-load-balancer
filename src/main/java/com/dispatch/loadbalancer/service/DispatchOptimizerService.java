package com.dispatch.loadbalancer.service;

import com.dispatch.loadbalancer.dto.DispatchDTOs.*;
import com.dispatch.loadbalancer.exception.DispatchException;
import com.dispatch.loadbalancer.model.DeliveryOrder;
import com.dispatch.loadbalancer.model.Vehicle;
import com.dispatch.loadbalancer.repository.DeliveryOrderRepository;
import com.dispatch.loadbalancer.util.HaversineUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Core dispatch optimization service.
 *
 * <p>Algorithm:
 * <ol>
 *   <li>Sort orders by priority (HIGH → MEDIUM → LOW), then by weight descending (first-fit decreasing).
 *   <li>For each order, find the nearest vehicle that still has capacity.
 *   <li>Assign the order to that vehicle and update the vehicle's running totals.
 *   <li>Orders that cannot fit in any vehicle are flagged as unassignable.
 * </ol>
 *
 * <p>Total travel distance per vehicle is computed as the sum of Haversine legs:
 * vehicle_start → order1 → order2 → … (nearest-neighbour routing).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DispatchOptimizerService {

    private final OrderService orderService;
    private final VehicleService vehicleService;
    private final DeliveryOrderRepository orderRepository;
    private final HaversineUtil haversineUtil;

    /**
     * Builds and returns the optimized dispatch plan.
     * Re-runs the assignment algorithm every time so the plan is always fresh.
     */
    @Transactional
    public DispatchPlanResponse generateDispatchPlan() {
        // ── Pre-condition checks ──────────────────────────────────────────────
        if (!orderService.hasOrders()) {
            throw new DispatchException("No delivery orders found. Please POST orders to /api/dispatch/orders first.");
        }
        if (!vehicleService.hasVehicles()) {
            throw new DispatchException("No vehicles found. Please POST vehicles to /api/dispatch/vehicles first.");
        }

        // ── Load data ─────────────────────────────────────────────────────────
        List<Vehicle> vehicles = vehicleService.getAllVehicles();
        List<DeliveryOrder> orders = orderService.getUnassignedOrdersSortedByPriority();

        // ── In-memory tracking structures ────────────────────────────────────
        // remainingCapacity[vehicleId] → how much weight capacity is left
        Map<String, Double> remainingCapacity = new HashMap<>();
        // assignedOrders[vehicleId] → ordered list of assigned orders
        Map<String, List<DeliveryOrder>> assignedOrders = new HashMap<>();
        // currentLat/Lon[vehicleId] → "cursor" position after last assignment (for distance calc)
        Map<String, Double> curLat = new HashMap<>();
        Map<String, Double> curLon = new HashMap<>();
        // totalDistance[vehicleId] → running distance total in km
        Map<String, Double> totalDistance = new HashMap<>();

        for (Vehicle v : vehicles) {
            remainingCapacity.put(v.getVehicleId(), v.getCapacity());
            assignedOrders.put(v.getVehicleId(), new ArrayList<>());
            curLat.put(v.getVehicleId(), v.getCurrentLatitude());
            curLon.put(v.getVehicleId(), v.getCurrentLongitude());
            totalDistance.put(v.getVehicleId(), 0.0);
        }

        List<DeliveryOrder> unassignableOrders = new ArrayList<>();

        // ── Assignment loop ───────────────────────────────────────────────────
        for (DeliveryOrder order : orders) {
            Vehicle bestVehicle = findNearestVehicleWithCapacity(
                    order, vehicles, remainingCapacity, curLat, curLon);

            if (bestVehicle == null) {
                unassignableOrders.add(order);
                log.warn("Order {} (weight={}, priority={}) could not be assigned — no vehicle has sufficient capacity.",
                        order.getOrderId(), order.getPackageWeight(), order.getPriority());
                continue;
            }

            String vid = bestVehicle.getVehicleId();

            // Update distance
            double leg = haversineUtil.calculateDistance(
                    curLat.get(vid), curLon.get(vid),
                    order.getLatitude(), order.getLongitude());
            totalDistance.merge(vid, leg, Double::sum);

            // Move cursor to this order's location
            curLat.put(vid, order.getLatitude());
            curLon.put(vid, order.getLongitude());

            // Deduct capacity
            remainingCapacity.merge(vid, -order.getPackageWeight(), Double::sum);

            // Track assignment in memory
            assignedOrders.get(vid).add(order);

            // Persist assignment to DB
            order.setAssigned(true);
            order.setVehicleId(vid);
            orderRepository.save(order);
        }

        if (!unassignableOrders.isEmpty()) {
            log.warn("{} order(s) could not be assigned due to capacity constraints: {}",
                    unassignableOrders.size(),
                    unassignableOrders.stream().map(DeliveryOrder::getOrderId).collect(Collectors.joining(", ")));
        }

        // ── Build response ────────────────────────────────────────────────────
        List<VehicleDispatchPlan> planList = vehicles.stream()
                .map(v -> buildVehiclePlan(v, assignedOrders.get(v.getVehicleId()), totalDistance.get(v.getVehicleId())))
                .collect(Collectors.toList());

        return DispatchPlanResponse.builder()
                .dispatchPlan(planList)
                .build();
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    /**
     * Finds the vehicle that is:
     *  1. Able to carry the order (remaining capacity >= package weight), AND
     *  2. Closest to the order's location (minimises marginal travel distance).
     */
    private Vehicle findNearestVehicleWithCapacity(
            DeliveryOrder order,
            List<Vehicle> vehicles,
            Map<String, Double> remainingCapacity,
            Map<String, Double> curLat,
            Map<String, Double> curLon) {

        Vehicle best = null;
        double bestDist = Double.MAX_VALUE;

        for (Vehicle v : vehicles) {
            double cap = remainingCapacity.get(v.getVehicleId());
            if (cap < order.getPackageWeight()) {
                continue; // skip if over capacity
            }
            double dist = haversineUtil.calculateDistance(
                    curLat.get(v.getVehicleId()), curLon.get(v.getVehicleId()),
                    order.getLatitude(), order.getLongitude());
            if (dist < bestDist) {
                bestDist = dist;
                best = v;
            }
        }
        return best;
    }

    /**
     * Constructs a VehicleDispatchPlan DTO from in-memory assignment state.
     */
    private VehicleDispatchPlan buildVehiclePlan(
            Vehicle vehicle,
            List<DeliveryOrder> orders,
            double distanceKm) {

        double totalLoad = orders.stream()
                .mapToDouble(DeliveryOrder::getPackageWeight)
                .sum();

        List<AssignedOrderDetail> details = orders.stream()
                .map(o -> AssignedOrderDetail.builder()
                        .orderId(o.getOrderId())
                        .latitude(o.getLatitude())
                        .longitude(o.getLongitude())
                        .address(o.getAddress())
                        .packageWeight(o.getPackageWeight())
                        .priority(o.getPriority())
                        .build())
                .collect(Collectors.toList());

        return VehicleDispatchPlan.builder()
                .vehicleId(vehicle.getVehicleId())
                .totalLoad(totalLoad)
                .totalDistance(haversineUtil.formatDistance(distanceKm))
                .assignedOrders(details)
                .build();
    }
}
