package com.dispatch.loadbalancer.repository;

import com.dispatch.loadbalancer.model.DeliveryOrder;
import com.dispatch.loadbalancer.model.Priority;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DeliveryOrderRepository extends JpaRepository<DeliveryOrder, String> {

    /**
     * Fetch all unassigned orders sorted by priority (HIGH first), then by weight descending.
     * This supports a greedy assignment strategy.
     */
    @Query("SELECT o FROM DeliveryOrder o WHERE o.assigned = false " +
           "ORDER BY o.priority ASC, o.packageWeight DESC")
    List<DeliveryOrder> findUnassignedOrdersSortedByPriority();

    /**
     * Fetch all orders assigned to a specific vehicle.
     */
    List<DeliveryOrder> findByVehicleIdOrderByPriorityAsc(String vehicleId);

    /**
     * Reset all assignments — used before re-running the dispatch optimizer.
     */
    @Modifying
    @Query("UPDATE DeliveryOrder o SET o.assigned = false, o.vehicleId = null")
    void resetAllAssignments();

    /**
     * Check if any orders exist (used for empty-state guard).
     */
    boolean existsByAssigned(boolean assigned);
}
