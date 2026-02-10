package com.dispatch.loadbalancer.controller;

import com.dispatch.loadbalancer.dto.DispatchDTOs.*;
import com.dispatch.loadbalancer.exception.DispatchException;
import com.dispatch.loadbalancer.model.Priority;
import com.dispatch.loadbalancer.service.DispatchOptimizerService;
import com.dispatch.loadbalancer.service.OrderService;
import com.dispatch.loadbalancer.service.VehicleService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DispatchController.class)
class DispatchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private OrderService orderService;

    @MockBean
    private VehicleService vehicleService;

    @MockBean
    private DispatchOptimizerService optimizerService;

    // ── POST /api/dispatch/orders ─────────────────────────────────────────────

    @Test
    @DisplayName("POST /orders with valid payload returns 200 and success message")
    void postOrdersSuccess() throws Exception {
        OrderRequest request = OrderRequest.builder()
                .orders(List.of(
                        OrderItem.builder()
                                .orderId("ORD001")
                                .latitude(28.6139)
                                .longitude(77.2090)
                                .address("Connaught Place, Delhi")
                                .packageWeight(15.0)
                                .priority(Priority.HIGH)
                                .build()
                ))
                .build();

        when(orderService.acceptOrders(any())).thenReturn(
                SimpleResponse.builder().message("Delivery orders accepted.").status("success").build()
        );

        mockMvc.perform(post("/api/dispatch/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.message").value("Delivery orders accepted."));
    }

    @Test
    @DisplayName("POST /orders with empty orders list returns 400")
    void postOrdersEmptyListReturnsBadRequest() throws Exception {
        OrderRequest request = OrderRequest.builder().orders(List.of()).build();

        mockMvc.perform(post("/api/dispatch/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"));
    }

    @Test
    @DisplayName("POST /orders with missing orderId returns 400")
    void postOrdersMissingOrderIdReturnsBadRequest() throws Exception {
        String json = """
                {
                  "orders": [{
                    "latitude": 28.6139,
                    "longitude": 77.2090,
                    "address": "Connaught Place, Delhi",
                    "packageWeight": 15.0,
                    "priority": "HIGH"
                  }]
                }
                """;

        mockMvc.perform(post("/api/dispatch/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasItem(containsString("orderId"))));
    }

    @Test
    @DisplayName("POST /orders with negative weight returns 400")
    void postOrdersNegativeWeightReturnsBadRequest() throws Exception {
        String json = """
                {
                  "orders": [{
                    "orderId": "ORD001",
                    "latitude": 28.6139,
                    "longitude": 77.2090,
                    "address": "Connaught Place, Delhi",
                    "packageWeight": -5.0,
                    "priority": "HIGH"
                  }]
                }
                """;

        mockMvc.perform(post("/api/dispatch/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /orders with invalid priority returns 400")
    void postOrdersInvalidPriorityReturnsBadRequest() throws Exception {
        String json = """
                {
                  "orders": [{
                    "orderId": "ORD001",
                    "latitude": 28.6139,
                    "longitude": 77.2090,
                    "address": "Connaught Place, Delhi",
                    "packageWeight": 10.0,
                    "priority": "URGENT"
                  }]
                }
                """;

        mockMvc.perform(post("/api/dispatch/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    // ── POST /api/dispatch/vehicles ───────────────────────────────────────────

    @Test
    @DisplayName("POST /vehicles with valid payload returns 200 and success message")
    void postVehiclesSuccess() throws Exception {
        VehicleRequest request = VehicleRequest.builder()
                .vehicles(List.of(
                        VehicleItem.builder()
                                .vehicleId("VEH001")
                                .capacity(100.0)
                                .currentLatitude(28.7041)
                                .currentLongitude(77.1025)
                                .currentAddress("Karol Bagh, Delhi")
                                .build()
                ))
                .build();

        when(vehicleService.acceptVehicles(any())).thenReturn(
                SimpleResponse.builder().message("Vehicle details accepted.").status("success").build()
        );

        mockMvc.perform(post("/api/dispatch/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.message").value("Vehicle details accepted."));
    }

    @Test
    @DisplayName("POST /vehicles with missing vehicleId returns 400")
    void postVehiclesMissingIdReturnsBadRequest() throws Exception {
        String json = """
                {
                  "vehicles": [{
                    "capacity": 100.0,
                    "currentLatitude": 28.7041,
                    "currentLongitude": 77.1025,
                    "currentAddress": "Karol Bagh, Delhi"
                  }]
                }
                """;

        mockMvc.perform(post("/api/dispatch/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasItem(containsString("vehicleId"))));
    }

    @Test
    @DisplayName("POST /vehicles with zero capacity returns 400")
    void postVehiclesZeroCapacityReturnsBadRequest() throws Exception {
        String json = """
                {
                  "vehicles": [{
                    "vehicleId": "VEH001",
                    "capacity": 0,
                    "currentLatitude": 28.7041,
                    "currentLongitude": 77.1025,
                    "currentAddress": "Karol Bagh, Delhi"
                  }]
                }
                """;

        mockMvc.perform(post("/api/dispatch/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    // ── GET /api/dispatch/plan ────────────────────────────────────────────────

    @Test
    @DisplayName("GET /plan returns 200 with valid dispatch plan structure")
    void getPlanSuccess() throws Exception {
        DispatchPlanResponse mockPlan = DispatchPlanResponse.builder()
                .dispatchPlan(List.of(
                        VehicleDispatchPlan.builder()
                                .vehicleId("VEH001")
                                .totalLoad(15.0)
                                .totalDistance("5.00 km")
                                .assignedOrders(List.of(
                                        AssignedOrderDetail.builder()
                                                .orderId("ORD001")
                                                .latitude(28.6139)
                                                .longitude(77.2090)
                                                .address("Connaught Place, Delhi")
                                                .packageWeight(15.0)
                                                .priority(Priority.HIGH)
                                                .build()
                                ))
                                .build()
                ))
                .build();

        when(optimizerService.generateDispatchPlan()).thenReturn(mockPlan);

        mockMvc.perform(get("/api/dispatch/plan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dispatchPlan", hasSize(1)))
                .andExpect(jsonPath("$.dispatchPlan[0].vehicleId").value("VEH001"))
                .andExpect(jsonPath("$.dispatchPlan[0].totalLoad").value(15.0))
                .andExpect(jsonPath("$.dispatchPlan[0].totalDistance").value("5.00 km"))
                .andExpect(jsonPath("$.dispatchPlan[0].assignedOrders[0].orderId").value("ORD001"))
                .andExpect(jsonPath("$.dispatchPlan[0].assignedOrders[0].priority").value("HIGH"));
    }

    @Test
    @DisplayName("GET /plan returns 422 when no orders have been submitted")
    void getPlanWithNoOrdersReturns422() throws Exception {
        when(optimizerService.generateDispatchPlan()).thenThrow(
                new DispatchException("No delivery orders found.")
        );

        mockMvc.perform(get("/api/dispatch/plan"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value("error"));
    }

    @Test
    @DisplayName("GET /plan returns 422 when no vehicles have been submitted")
    void getPlanWithNoVehiclesReturns422() throws Exception {
        when(optimizerService.generateDispatchPlan()).thenThrow(
                new DispatchException("No vehicles found.")
        );

        mockMvc.perform(get("/api/dispatch/plan"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value("error"));
    }
}
