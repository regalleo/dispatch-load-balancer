package com.dispatch.loadbalancer.service;

import com.dispatch.loadbalancer.dto.DispatchDTOs.*;
import com.dispatch.loadbalancer.model.DeliveryOrder;
import com.dispatch.loadbalancer.repository.DeliveryOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final DeliveryOrderRepository orderRepository;

    /**
     * Accepts a list of orders and persists them using upsert semantics.
     * If an order with the same orderId already exists, it is updated.
     * Also resets all existing assignments so the plan can be regenerated.
     */
    @Transactional
    public SimpleResponse acceptOrders(OrderRequest request) {
        List<DeliveryOrder> entities = request.getOrders()
                .stream()
                .map(this::mapToEntity)
                .collect(Collectors.toList());

        // saveAll: performs INSERT if new, UPDATE (merge) if PK already exists — i.e. upsert
        orderRepository.saveAll(entities);

        // Reset all assignments since the order pool changed
        orderRepository.resetAllAssignments();

        log.info("Accepted and persisted {} delivery orders.", entities.size());

        return SimpleResponse.builder()
                .message("Delivery orders accepted.")
                .status("success")
                .build();
    }

    /**
     * Returns all unassigned orders sorted by priority for the dispatch optimizer.
     */
    public List<DeliveryOrder> getUnassignedOrdersSortedByPriority() {
        return orderRepository.findUnassignedOrdersSortedByPriority();
    }

    /**
     * Returns all orders assigned to the given vehicle.
     */
    public List<DeliveryOrder> getOrdersByVehicleId(String vehicleId) {
        return orderRepository.findByVehicleIdOrderByPriorityAsc(vehicleId);
    }

    /**
     * Returns true if there are any orders stored.
     */
    public boolean hasOrders() {
        return orderRepository.count() > 0;
    }

    // ─── Mapper ───────────────────────────────────────────────────────────────

    private DeliveryOrder mapToEntity(OrderItem item) {
        return DeliveryOrder.builder()
                .orderId(item.getOrderId())
                .latitude(item.getLatitude())
                .longitude(item.getLongitude())
                .address(item.getAddress())
                .packageWeight(item.getPackageWeight())
                .priority(item.getPriority())
                .assigned(false)
                .vehicleId(null)
                .build();
    }
}
