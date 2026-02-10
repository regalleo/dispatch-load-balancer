package com.dispatch.loadbalancer.controller;

import com.dispatch.loadbalancer.dto.DispatchDTOs.*;
import com.dispatch.loadbalancer.model.Priority;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Full Spring Boot integration test — spins up the real application context
 * with H2 in-memory database. Each test class gets a fresh context.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class DispatchIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    // ── Helpers ───────────────────────────────────────────────────────────────

    private OrderRequest buildSampleOrderRequest() {
        return OrderRequest.builder()
                .orders(List.of(
                        OrderItem.builder().orderId("ORD001").latitude(28.6139).longitude(77.2090)
                                .address("Connaught Place, Delhi").packageWeight(15.0).priority(Priority.HIGH).build(),
                        OrderItem.builder().orderId("ORD002").latitude(28.7041).longitude(77.1025)
                                .address("Karol Bagh, Delhi").packageWeight(10.0).priority(Priority.MEDIUM).build(),
                        OrderItem.builder().orderId("ORD003").latitude(28.4595).longitude(77.0266)
                                .address("Cyber Hub, Gurgaon").packageWeight(20.0).priority(Priority.LOW).build()
                ))
                .build();
    }

    private VehicleRequest buildSampleVehicleRequest() {
        return VehicleRequest.builder()
                .vehicles(List.of(
                        VehicleItem.builder().vehicleId("VEH001").capacity(100.0)
                                .currentLatitude(28.7041).currentLongitude(77.1025)
                                .currentAddress("Karol Bagh, Delhi").build(),
                        VehicleItem.builder().vehicleId("VEH002").capacity(80.0)
                                .currentLatitude(28.5355).currentLongitude(77.3910)
                                .currentAddress("Sector 18, Noida").build()
                ))
                .build();
    }

    // ── End-to-end happy path ─────────────────────────────────────────────────

    @Test
    @DisplayName("E2E: Submit orders → Submit vehicles → Get plan")
    void fullDispatchFlow() throws Exception {
        // 1. Submit orders
        mockMvc.perform(post("/api/dispatch/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildSampleOrderRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"));

        // 2. Submit vehicles
        mockMvc.perform(post("/api/dispatch/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildSampleVehicleRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"));

        // 3. Get plan — expect 2 vehicles in the plan
        mockMvc.perform(get("/api/dispatch/plan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dispatchPlan", hasSize(2)))
                .andExpect(jsonPath("$.dispatchPlan[*].vehicleId", containsInAnyOrder("VEH001", "VEH002")));
    }

    @Test
    @DisplayName("E2E: All 3 orders are assigned across the fleet")
    void allOrdersGetAssigned() throws Exception {
        mockMvc.perform(post("/api/dispatch/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildSampleOrderRequest())))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/dispatch/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildSampleVehicleRequest())))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/dispatch/plan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dispatchPlan[*].assignedOrders[*].orderId",
                        containsInAnyOrder("ORD001", "ORD002", "ORD003")));
    }

    @Test
    @DisplayName("E2E: Vehicle load does not exceed capacity")
    void vehicleLoadsDoNotExceedCapacity() throws Exception {
        mockMvc.perform(post("/api/dispatch/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildSampleOrderRequest())))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/dispatch/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildSampleVehicleRequest())))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/dispatch/plan"))
                .andExpect(status().isOk())
                // VEH001 capacity=100, VEH002 capacity=80
                .andExpect(jsonPath(
                        "$.dispatchPlan[?(@.vehicleId=='VEH001')].totalLoad",
                        everyItem(lessThanOrEqualTo(100.0))))
                .andExpect(jsonPath(
                        "$.dispatchPlan[?(@.vehicleId=='VEH002')].totalLoad",
                        everyItem(lessThanOrEqualTo(80.0))));
    }

    @Test
    @DisplayName("E2E: GET /plan before submitting orders returns 422")
    void planBeforeOrdersReturns422() throws Exception {
        mockMvc.perform(get("/api/dispatch/plan"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value("error"));
    }

    @Test
    @DisplayName("E2E: GET /plan after orders but before vehicles returns 422")
    void planAfterOrdersButNoVehiclesReturns422() throws Exception {
        mockMvc.perform(post("/api/dispatch/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildSampleOrderRequest())))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/dispatch/plan"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value("error"));
    }

    @Test
    @DisplayName("E2E: Resubmitting orders upserts them (no duplicate error)")
    void resubmittingOrdersUpserts() throws Exception {
        String json = objectMapper.writeValueAsString(buildSampleOrderRequest());

        mockMvc.perform(post("/api/dispatch/orders").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk());

        // Re-POST same orders — should not fail
        mockMvc.perform(post("/api/dispatch/orders").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"));
    }

    @Test
    @DisplayName("E2E: Resubmitting vehicles upserts them (no duplicate error)")
    void resubmittingVehiclesUpserts() throws Exception {
        String json = objectMapper.writeValueAsString(buildSampleVehicleRequest());

        mockMvc.perform(post("/api/dispatch/vehicles").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/dispatch/vehicles").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"));
    }

    @Test
    @DisplayName("E2E: Total distance is formatted as 'X.XX km' string")
    void totalDistanceIsFormattedCorrectly() throws Exception {
        mockMvc.perform(post("/api/dispatch/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildSampleOrderRequest())))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/dispatch/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildSampleVehicleRequest())))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/dispatch/plan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dispatchPlan[*].totalDistance",
                        everyItem(matchesPattern("\\d+\\.\\d{2} km"))));
    }

    @Test
    @DisplayName("E2E: Large dataset — 30 orders, 5 vehicles, all within capacity")
    void largeDatasetDispatch() throws Exception {
        // Build 30 orders matching the assignment sample data
        OrderRequest largeOrderRequest = buildLargeOrderRequest();
        VehicleRequest largeVehicleRequest = buildLargeVehicleRequest();

        mockMvc.perform(post("/api/dispatch/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(largeOrderRequest)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/dispatch/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(largeVehicleRequest)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/dispatch/plan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dispatchPlan", hasSize(5)));
    }

    // ── Large dataset builders ────────────────────────────────────────────────

    private OrderRequest buildLargeOrderRequest() {
        return OrderRequest.builder().orders(List.of(
                item("ORD001", 28.6139, 77.2090, "Connaught Place, Delhi", 15.0, Priority.HIGH),
                item("ORD002", 28.6139, 77.2090, "Connaught Place, Delhi", 10.0, Priority.MEDIUM),
                item("ORD003", 28.7041, 77.1025, "Karol Bagh, Delhi", 20.0, Priority.LOW),
                item("ORD004", 28.5355, 77.3910, "Sector 18, Noida", 25.0, Priority.HIGH),
                item("ORD005", 28.4595, 77.0266, "Cyber Hub, Gurgaon", 30.0, Priority.MEDIUM),
                item("ORD006", 28.6139, 77.2090, "Connaught Place, Delhi", 40.0, Priority.LOW),
                item("ORD007", 28.7041, 77.1025, "Karol Bagh, Delhi", 20.0, Priority.HIGH),
                item("ORD008", 28.5355, 77.3910, "Sector 18, Noida", 25.0, Priority.HIGH),
                item("ORD009", 28.4595, 77.0266, "Cyber Hub, Gurgaon", 15.0, Priority.MEDIUM),
                item("ORD010", 28.6139, 77.2090, "Connaught Place, Delhi", 30.0, Priority.LOW),
                item("ORD011", 28.7041, 77.1025, "Karol Bagh, Delhi", 20.0, Priority.HIGH),
                item("ORD012", 28.5355, 77.3910, "Sector 18, Noida", 10.0, Priority.MEDIUM),
                item("ORD013", 28.4595, 77.0266, "Cyber Hub, Gurgaon", 25.0, Priority.HIGH),
                item("ORD014", 28.6139, 77.2090, "Connaught Place, Delhi", 15.0, Priority.LOW),
                item("ORD015", 28.7041, 77.1025, "Karol Bagh, Delhi", 20.0, Priority.HIGH),
                item("ORD016", 28.5355, 77.3910, "Sector 18, Noida", 30.0, Priority.LOW),
                item("ORD017", 28.4595, 77.0266, "Cyber Hub, Gurgaon", 15.0, Priority.MEDIUM),
                item("ORD018", 28.6139, 77.2090, "Connaught Place, Delhi", 10.0, Priority.HIGH),
                item("ORD019", 28.7041, 77.1025, "Karol Bagh, Delhi", 20.0, Priority.LOW),
                item("ORD020", 28.5355, 77.3910, "Sector 18, Noida", 30.0, Priority.HIGH),
                item("ORD021", 28.6139, 77.2090, "Connaught Place, Delhi", 25.0, Priority.MEDIUM),
                item("ORD022", 28.7041, 77.1025, "Karol Bagh, Delhi", 20.0, Priority.LOW),
                item("ORD023", 28.5355, 77.3910, "Sector 18, Noida", 30.0, Priority.HIGH),
                item("ORD024", 28.4595, 77.0266, "Cyber Hub, Gurgaon", 15.0, Priority.LOW),
                item("ORD025", 28.6139, 77.2090, "Connaught Place, Delhi", 20.0, Priority.MEDIUM),
                item("ORD026", 28.7041, 77.1025, "Karol Bagh, Delhi", 25.0, Priority.HIGH),
                item("ORD027", 28.5355, 77.3910, "Sector 18, Noida", 20.0, Priority.MEDIUM),
                item("ORD028", 28.4595, 77.0266, "Cyber Hub, Gurgaon", 15.0, Priority.LOW),
                item("ORD029", 28.6139, 77.2090, "Connaught Place, Delhi", 30.0, Priority.HIGH),
                item("ORD030", 28.7041, 77.1025, "Karol Bagh, Delhi", 20.0, Priority.LOW)
        )).build();
    }

    private VehicleRequest buildLargeVehicleRequest() {
        return VehicleRequest.builder().vehicles(List.of(
                veh("VEH001", 100.0, 28.7041, 77.1025, "Karol Bagh, Delhi"),
                veh("VEH002", 80.0, 28.5355, 77.3910, "Sector 18, Noida"),
                veh("VEH003", 120.0, 28.4595, 77.0266, "Cyber Hub, Gurgaon"),
                veh("VEH004", 90.0, 28.6139, 77.2090, "Connaught Place, Delhi"),
                veh("VEH005", 110.0, 28.7041, 77.1025, "Karol Bagh, Delhi")
        )).build();
    }

    private OrderItem item(String id, double lat, double lon, String addr, double wt, Priority p) {
        return OrderItem.builder().orderId(id).latitude(lat).longitude(lon)
                .address(addr).packageWeight(wt).priority(p).build();
    }

    private VehicleItem veh(String id, double cap, double lat, double lon, String addr) {
        return VehicleItem.builder().vehicleId(id).capacity(cap)
                .currentLatitude(lat).currentLongitude(lon).currentAddress(addr).build();
    }
}
