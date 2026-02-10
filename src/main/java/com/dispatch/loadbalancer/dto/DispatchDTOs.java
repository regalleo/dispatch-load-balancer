package com.dispatch.loadbalancer.dto;

import com.dispatch.loadbalancer.model.Priority;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

// ─────────────────────────────────────────────────────────────
// ORDER REQUEST DTOs
// ─────────────────────────────────────────────────────────────

public class DispatchDTOs {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderRequest {
        @NotNull(message = "Orders list must not be null")
        @NotEmpty(message = "Orders list must not be empty")
        @Valid
        private List<OrderItem> orders;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderItem {

        @NotBlank(message = "orderId must not be blank")
        private String orderId;

        @NotNull(message = "latitude must not be null")
        @DecimalMin(value = "-90.0", message = "latitude must be >= -90")
        @DecimalMax(value = "90.0", message = "latitude must be <= 90")
        private Double latitude;

        @NotNull(message = "longitude must not be null")
        @DecimalMin(value = "-180.0", message = "longitude must be >= -180")
        @DecimalMax(value = "180.0", message = "longitude must be <= 180")
        private Double longitude;

        @NotBlank(message = "address must not be blank")
        private String address;

        @NotNull(message = "packageWeight must not be null")
        @Positive(message = "packageWeight must be positive")
        private Double packageWeight;

        @NotNull(message = "priority must not be null")
        private Priority priority;
    }

    // ─────────────────────────────────────────────────────────────
    // VEHICLE REQUEST DTOs
    // ─────────────────────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VehicleRequest {
        @NotNull(message = "Vehicles list must not be null")
        @NotEmpty(message = "Vehicles list must not be empty")
        @Valid
        private List<VehicleItem> vehicles;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VehicleItem {

        @NotBlank(message = "vehicleId must not be blank")
        private String vehicleId;

        @NotNull(message = "capacity must not be null")
        @Positive(message = "capacity must be positive")
        private Double capacity;

        @NotNull(message = "currentLatitude must not be null")
        @DecimalMin(value = "-90.0", message = "currentLatitude must be >= -90")
        @DecimalMax(value = "90.0", message = "currentLatitude must be <= 90")
        private Double currentLatitude;

        @NotNull(message = "currentLongitude must not be null")
        @DecimalMin(value = "-180.0", message = "currentLongitude must be >= -180")
        @DecimalMax(value = "180.0", message = "currentLongitude must be <= 180")
        private Double currentLongitude;

        @NotBlank(message = "currentAddress must not be blank")
        private String currentAddress;
    }

    // ─────────────────────────────────────────────────────────────
    // RESPONSE DTOs
    // ─────────────────────────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SimpleResponse {
        private String message;
        private String status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DispatchPlanResponse {
        private List<VehicleDispatchPlan> dispatchPlan;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VehicleDispatchPlan {
        private String vehicleId;
        private Double totalLoad;
        private String totalDistance;
        private List<AssignedOrderDetail> assignedOrders;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AssignedOrderDetail {
        private String orderId;
        private Double latitude;
        private Double longitude;
        private String address;
        private Double packageWeight;
        private Priority priority;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ErrorResponse {
        private String message;
        private String status;
        private List<String> errors;
    }
}
