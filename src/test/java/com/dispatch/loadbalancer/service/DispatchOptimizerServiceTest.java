package com.dispatch.loadbalancer.service;

import com.dispatch.loadbalancer.dto.DispatchDTOs.*;
import com.dispatch.loadbalancer.exception.DispatchException;
import com.dispatch.loadbalancer.model.DeliveryOrder;
import com.dispatch.loadbalancer.model.Priority;
import com.dispatch.loadbalancer.model.Vehicle;
import com.dispatch.loadbalancer.repository.DeliveryOrderRepository;
import com.dispatch.loadbalancer.util.HaversineUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DispatchOptimizerServiceTest {

    @Mock
    private OrderService orderService;

    @Mock
    private VehicleService vehicleService;

    @Mock
    private DeliveryOrderRepository orderRepository;

    @Mock
    private HaversineUtil haversineUtil;

    @InjectMocks
    private DispatchOptimizerService optimizerService;

    private Vehicle vehicle1;
    private Vehicle vehicle2;
    private DeliveryOrder highPriorityOrder;
    private DeliveryOrder mediumPriorityOrder;
    private DeliveryOrder lowPriorityOrder;
    private DeliveryOrder heavyOrder;

    @BeforeEach
    void setUp() {
        vehicle1 = Vehicle.builder()
                .vehicleId("VEH001")
                .capacity(100.0)
                .currentLatitude(28.7041)
                .currentLongitude(77.1025)
                .currentAddress("Karol Bagh, Delhi")
                .build();

        vehicle2 = Vehicle.builder()
                .vehicleId("VEH002")
                .capacity(80.0)
                .currentLatitude(28.5355)
                .currentLongitude(77.3910)
                .currentAddress("Sector 18, Noida")
                .build();

        highPriorityOrder = DeliveryOrder.builder()
                .orderId("ORD001")
                .latitude(28.6139)
                .longitude(77.2090)
                .address("Connaught Place, Delhi")
                .packageWeight(15.0)
                .priority(Priority.HIGH)
                .assigned(false)
                .build();

        mediumPriorityOrder = DeliveryOrder.builder()
                .orderId("ORD002")
                .latitude(28.5355)
                .longitude(77.3910)
                .address("Sector 18, Noida")
                .packageWeight(10.0)
                .priority(Priority.MEDIUM)
                .assigned(false)
                .build();

        lowPriorityOrder = DeliveryOrder.builder()
                .orderId("ORD003")
                .latitude(28.4595)
                .longitude(77.0266)
                .address("Cyber Hub, Gurgaon")
                .packageWeight(5.0)
                .priority(Priority.LOW)
                .assigned(false)
                .build();

        heavyOrder = DeliveryOrder.builder()
                .orderId("ORD_HEAVY")
                .latitude(28.6139)
                .longitude(77.2090)
                .address("Connaught Place, Delhi")
                .packageWeight(200.0) // exceeds all vehicle capacities
                .priority(Priority.HIGH)
                .assigned(false)
                .build();
    }

    // ── No orders / vehicles guards ───────────────────────────────────────────

    @Test
    @DisplayName("Throws DispatchException when no orders exist")
    void throwsWhenNoOrders() {
        when(orderService.hasOrders()).thenReturn(false);

        assertThatThrownBy(() -> optimizerService.generateDispatchPlan())
                .isInstanceOf(DispatchException.class)
                .hasMessageContaining("No delivery orders found");
    }

    @Test
    @DisplayName("Throws DispatchException when no vehicles exist")
    void throwsWhenNoVehicles() {
        when(orderService.hasOrders()).thenReturn(true);
        when(vehicleService.hasVehicles()).thenReturn(false);

        assertThatThrownBy(() -> optimizerService.generateDispatchPlan())
                .isInstanceOf(DispatchException.class)
                .hasMessageContaining("No vehicles found");
    }

    // ── Basic plan generation ─────────────────────────────────────────────────

    @Test
    @DisplayName("Generates dispatch plan with correct number of vehicle entries")
    void generatesPlanWithCorrectVehicleCount() {
        when(orderService.hasOrders()).thenReturn(true);
        when(vehicleService.hasVehicles()).thenReturn(true);
        when(vehicleService.getAllVehicles()).thenReturn(List.of(vehicle1, vehicle2));
        when(orderService.getUnassignedOrdersSortedByPriority())
                .thenReturn(List.of(highPriorityOrder, mediumPriorityOrder));
        when(haversineUtil.calculateDistance(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(5.0);
        when(haversineUtil.formatDistance(anyDouble())).thenCallRealMethod();
        when(orderRepository.save(any())).thenReturn(null);

        DispatchPlanResponse plan = optimizerService.generateDispatchPlan();

        assertThat(plan.getDispatchPlan()).hasSize(2);
    }

    @Test
    @DisplayName("Assigns high priority order before medium priority order")
    void assignsHighPriorityFirst() {
        when(orderService.hasOrders()).thenReturn(true);
        when(vehicleService.hasVehicles()).thenReturn(true);
        when(vehicleService.getAllVehicles()).thenReturn(List.of(vehicle1));
        // Orders already sorted (HIGH first) as repository query would return
        when(orderService.getUnassignedOrdersSortedByPriority())
                .thenReturn(List.of(highPriorityOrder, mediumPriorityOrder, lowPriorityOrder));
        when(haversineUtil.calculateDistance(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(3.0);
        when(haversineUtil.formatDistance(anyDouble())).thenCallRealMethod();
        when(orderRepository.save(any())).thenReturn(null);

        DispatchPlanResponse plan = optimizerService.generateDispatchPlan();

        VehicleDispatchPlan vehiclePlan = plan.getDispatchPlan().get(0);
        assertThat(vehiclePlan.getAssignedOrders()).isNotEmpty();

        // HIGH priority order should appear first in results
        List<String> assignedIds = vehiclePlan.getAssignedOrders()
                .stream().map(AssignedOrderDetail::getOrderId).toList();
        assertThat(assignedIds.get(0)).isEqualTo("ORD001");
    }

    @Test
    @DisplayName("Does not assign order that exceeds all vehicle capacities")
    void skipsOrdersExceedingCapacity() {
        when(orderService.hasOrders()).thenReturn(true);
        when(vehicleService.hasVehicles()).thenReturn(true);
        when(vehicleService.getAllVehicles()).thenReturn(List.of(vehicle1, vehicle2));
        when(orderService.getUnassignedOrdersSortedByPriority())
                .thenReturn(List.of(heavyOrder));
        when(haversineUtil.calculateDistance(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(5.0);
        when(haversineUtil.formatDistance(anyDouble())).thenCallRealMethod();

        DispatchPlanResponse plan = optimizerService.generateDispatchPlan();

        // No order should have been assigned to any vehicle
        plan.getDispatchPlan().forEach(vp ->
                assertThat(vp.getAssignedOrders()).isEmpty()
        );
        // Save should NOT have been called since order was unassignable
        verify(orderRepository, never()).save(any());
    }

    @Test
    @DisplayName("Total load matches sum of assigned package weights")
    void totalLoadMatchesAssignedWeights() {
        when(orderService.hasOrders()).thenReturn(true);
        when(vehicleService.hasVehicles()).thenReturn(true);
        when(vehicleService.getAllVehicles()).thenReturn(List.of(vehicle1));
        when(orderService.getUnassignedOrdersSortedByPriority())
                .thenReturn(List.of(highPriorityOrder, mediumPriorityOrder));
        when(haversineUtil.calculateDistance(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(2.0);
        when(haversineUtil.formatDistance(anyDouble())).thenCallRealMethod();
        when(orderRepository.save(any())).thenReturn(null);

        DispatchPlanResponse plan = optimizerService.generateDispatchPlan();

        VehicleDispatchPlan vp = plan.getDispatchPlan().get(0);
        double expectedLoad = highPriorityOrder.getPackageWeight() + mediumPriorityOrder.getPackageWeight();
        assertThat(vp.getTotalLoad()).isEqualTo(expectedLoad);
    }

    @Test
    @DisplayName("Vehicle capacity is not exceeded for any vehicle")
    void vehicleCapacityIsNeverExceeded() {
        when(orderService.hasOrders()).thenReturn(true);
        when(vehicleService.hasVehicles()).thenReturn(true);
        when(vehicleService.getAllVehicles()).thenReturn(List.of(vehicle1, vehicle2));
        when(orderService.getUnassignedOrdersSortedByPriority())
                .thenReturn(List.of(highPriorityOrder, mediumPriorityOrder, lowPriorityOrder));
        when(haversineUtil.calculateDistance(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(5.0);
        when(haversineUtil.formatDistance(anyDouble())).thenCallRealMethod();
        when(orderRepository.save(any())).thenReturn(null);

        DispatchPlanResponse plan = optimizerService.generateDispatchPlan();

        plan.getDispatchPlan().forEach(vp -> {
            // Find the vehicle to check capacity
            double cap = "VEH001".equals(vp.getVehicleId()) ? 100.0 : 80.0;
            assertThat(vp.getTotalLoad()).isLessThanOrEqualTo(cap);
        });
    }

    @Test
    @DisplayName("Empty order list results in all vehicles with 0 load and 0 distance")
    void emptyOrdersResultInEmptyPlan() {
        when(orderService.hasOrders()).thenReturn(true);
        when(vehicleService.hasVehicles()).thenReturn(true);
        when(vehicleService.getAllVehicles()).thenReturn(List.of(vehicle1));
        when(orderService.getUnassignedOrdersSortedByPriority())
                .thenReturn(Collections.emptyList());
        when(haversineUtil.formatDistance(0.0)).thenReturn("0.00 km");

        DispatchPlanResponse plan = optimizerService.generateDispatchPlan();

        VehicleDispatchPlan vp = plan.getDispatchPlan().get(0);
        assertThat(vp.getAssignedOrders()).isEmpty();
        assertThat(vp.getTotalLoad()).isEqualTo(0.0);
        assertThat(vp.getTotalDistance()).isEqualTo("0.00 km");
    }
}
