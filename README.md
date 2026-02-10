# Dispatch Load Balancer

A Spring Boot REST API that optimizes allocation of delivery orders to a fleet of vehicles,
minimizing total travel distance while respecting vehicle capacity and order priority.

---

## Tech Stack

| Layer        | Technology                          |
|--------------|-------------------------------------|
| Framework    | Spring Boot 3.2 (Java 17)           |
| Persistence  | Spring Data JPA + H2 (in-memory DB) |
| Validation   | Jakarta Bean Validation             |
| Build        | Maven                               |
| Testing      | JUnit 5, Mockito, MockMvc           |
| Distance     | Haversine Formula                   |

---

## File Structure

```
dispatch-load-balancer/
├── pom.xml
├── README.md
└── src/
    ├── main/
    │   ├── java/com/dispatch/loadbalancer/
    │   │   ├── DispatchLoadBalancerApplication.java    ← Spring Boot entry point
    │   │   ├── controller/
    │   │   │   └── DispatchController.java             ← REST endpoints
    │   │   ├── service/
    │   │   │   ├── OrderService.java                   ← Order persistence logic
    │   │   │   ├── VehicleService.java                 ← Vehicle persistence logic
    │   │   │   └── DispatchOptimizerService.java       ← Core assignment algorithm
    │   │   ├── model/
    │   │   │   ├── DeliveryOrder.java                  ← JPA entity
    │   │   │   ├── Vehicle.java                        ← JPA entity
    │   │   │   └── Priority.java                       ← Enum (HIGH, MEDIUM, LOW)
    │   │   ├── dto/
    │   │   │   └── DispatchDTOs.java                   ← All request/response DTOs
    │   │   ├── repository/
    │   │   │   ├── DeliveryOrderRepository.java        ← JPA repository
    │   │   │   └── VehicleRepository.java              ← JPA repository
    │   │   ├── exception/
    │   │   │   ├── DispatchException.java
    │   │   │   ├── ResourceNotFoundException.java
    │   │   │   └── GlobalExceptionHandler.java         ← @RestControllerAdvice
    │   │   ├── config/                                 ← (reserved for future config)
    │   │   └── util/
    │   │       └── HaversineUtil.java                  ← Distance calculation
    │   └── resources/
    │       └── application.properties
    └── test/
        └── java/com/dispatch/loadbalancer/
            ├── controller/
            │   ├── DispatchControllerTest.java         ← MockMvc unit tests
            │   └── DispatchIntegrationTest.java        ← Full Spring context tests
            ├── service/
            │   └── DispatchOptimizerServiceTest.java   ← Algorithm unit tests
            └── util/
                └── HaversineUtilTest.java              ← Distance formula tests
```

---

## Prerequisites

- **Java 17+** — check with `java -version`
- **Maven 3.8+** — check with `mvn -version`
- No external database required (H2 in-memory)

---

## How to Run

### 1. Clone / extract the project

```bash
cd dispatch-load-balancer
```

### 2. Build the project

```bash
mvn clean package -DskipTests
```

### 3. Run the application

```bash
mvn spring-boot:run
```

Or run the JAR directly:

```bash
java -jar target/load-balancer-1.0.0.jar
```

The server starts on **http://localhost:8080**

### 4. Run tests

```bash
mvn test
```

---

## API Reference

Base URL: `http://localhost:8080`

---

### 1. Submit Delivery Orders

**POST** `/api/dispatch/orders`

Accepts and persists delivery orders. Re-posting the same `orderId` performs an **upsert** (update). Resets all current assignments so the plan is recalculated fresh.

**Request Body:**
```json
{
  "orders": [
    {
      "orderId": "ORD001",
      "latitude": 28.6139,
      "longitude": 77.2090,
      "address": "Connaught Place, Delhi, India",
      "packageWeight": 15,
      "priority": "HIGH"
    },
    {
      "orderId": "ORD002",
      "latitude": 28.7041,
      "longitude": 77.1025,
      "address": "Karol Bagh, Delhi, India",
      "packageWeight": 10,
      "priority": "MEDIUM"
    }
  ]
}
```

**Validation rules:**
- `orderId` — non-blank string
- `latitude` — number between -90 and 90
- `longitude` — number between -180 and 180
- `address` — non-blank string
- `packageWeight` — positive number
- `priority` — one of: `HIGH`, `MEDIUM`, `LOW`

**Success Response (200):**
```json
{
  "message": "Delivery orders accepted.",
  "status": "success"
}
```

**Error Response (400):**
```json
{
  "message": "Validation failed",
  "status": "error",
  "errors": [
    "orderId must not be blank",
    "packageWeight must be positive"
  ]
}
```

---

### 2. Submit Fleet Details

**POST** `/api/dispatch/vehicles`

Accepts and persists vehicle details. Re-posting the same `vehicleId` performs an **upsert**.

**Request Body:**
```json
{
  "vehicles": [
    {
      "vehicleId": "VEH001",
      "capacity": 100,
      "currentLatitude": 28.7041,
      "currentLongitude": 77.1025,
      "currentAddress": "Karol Bagh, Delhi, India"
    },
    {
      "vehicleId": "VEH002",
      "capacity": 80,
      "currentLatitude": 28.5355,
      "currentLongitude": 77.3910,
      "currentAddress": "Sector 18, Noida, Uttar Pradesh, India"
    }
  ]
}
```

**Success Response (200):**
```json
{
  "message": "Vehicle details accepted.",
  "status": "success"
}
```

---

### 3. Get Dispatch Plan

**GET** `/api/dispatch/plan`

Generates and returns the optimized dispatch plan. Computed fresh on every call.

**Success Response (200):**
```json
{
  "dispatchPlan": [
    {
      "vehicleId": "VEH001",
      "totalLoad": 25.0,
      "totalDistance": "12.34 km",
      "assignedOrders": [
        {
          "orderId": "ORD001",
          "latitude": 28.6139,
          "longitude": 77.2090,
          "address": "Connaught Place, Delhi, India",
          "packageWeight": 15.0,
          "priority": "HIGH"
        }
      ]
    }
  ]
}
```

**Error Response (422) — when no orders or vehicles submitted:**
```json
{
  "message": "No delivery orders found. Please POST orders to /api/dispatch/orders first.",
  "status": "error",
  "errors": ["No delivery orders found. Please POST orders to /api/dispatch/orders first."]
}
```

---

## Optimization Algorithm

The dispatch optimizer uses a **priority-aware nearest-vehicle greedy algorithm**:

1. **Sort orders** by priority (`HIGH` → `MEDIUM` → `LOW`), then by weight descending (First-Fit Decreasing heuristic to fill vehicles efficiently).
2. **For each order**, find the nearest vehicle (by Haversine distance from its current position / last delivery cursor) that still has remaining capacity.
3. **Assign** the order to that vehicle and advance its position cursor.
4. **Unassignable orders** (weight exceeds all vehicle capacities) are logged and skipped — they do not appear in any vehicle's `assignedOrders`.
5. **Total distance** per vehicle = sum of Haversine leg distances: `start → order1 → order2 → …`

### Haversine Formula

```
a = sin²(Δlat/2) + cos(lat1) · cos(lat2) · sin²(Δlon/2)
c = 2 · atan2(√a, √(1−a))
d = R · c        (R = 6371 km)
```

---

## H2 Console (Debug)

While the app is running, you can inspect the database at:

**http://localhost:8080/h2-console**

- JDBC URL: `jdbc:h2:mem:dispatchdb`
- Username: `sa`
- Password: *(leave blank)*

---

## Postman Quick Start

Import the sample requests below or use `curl`:

```bash
# 1. Submit orders
curl -X POST http://localhost:8080/api/dispatch/orders \
  -H "Content-Type: application/json" \
  -d '{
    "orders": [
      {"orderId":"ORD001","latitude":28.6139,"longitude":77.2090,"address":"Connaught Place, Delhi","packageWeight":15,"priority":"HIGH"},
      {"orderId":"ORD002","latitude":28.7041,"longitude":77.1025,"address":"Karol Bagh, Delhi","packageWeight":10,"priority":"MEDIUM"}
    ]
  }'

# 2. Submit vehicles
curl -X POST http://localhost:8080/api/dispatch/vehicles \
  -H "Content-Type: application/json" \
  -d '{
    "vehicles": [
      {"vehicleId":"VEH001","capacity":100,"currentLatitude":28.7041,"currentLongitude":77.1025,"currentAddress":"Karol Bagh, Delhi"},
      {"vehicleId":"VEH002","capacity":80,"currentLatitude":28.5355,"currentLongitude":77.3910,"currentAddress":"Sector 18, Noida"}
    ]
  }'

# 3. Get plan
curl http://localhost:8080/api/dispatch/plan
```

---

## Error Handling Summary

| Scenario                          | HTTP Status | Response field  |
|-----------------------------------|-------------|-----------------|
| Missing/invalid field             | 400         | `errors[]`      |
| Invalid priority value            | 400         | `errors[]`      |
| No orders submitted yet           | 422         | `message`       |
| No vehicles submitted yet         | 422         | `message`       |
| Order too heavy for any vehicle   | Logged only | (order skipped) |
| Unexpected server error           | 500         | `message`       |
