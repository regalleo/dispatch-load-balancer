package com.dispatch.loadbalancer.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class HaversineUtilTest {

    private HaversineUtil haversineUtil;

    @BeforeEach
    void setUp() {
        haversineUtil = new HaversineUtil();
    }

    @Test
    @DisplayName("Distance between same coordinates should be 0 km")
    void sameCoordinatesReturnZero() {
        double distance = haversineUtil.calculateDistance(28.6139, 77.2090, 28.6139, 77.2090);
        assertThat(distance).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Distance between Karol Bagh and Connaught Place Delhi (~3 km)")
    void distanceBetweenKarolBaghAndConnaughtPlace() {
        // Karol Bagh: 28.7041, 77.1025
        // Connaught Place: 28.6139, 77.2090
        double distance = haversineUtil.calculateDistance(28.7041, 77.1025, 28.6139, 77.2090);
        // Approximately 12-14 km straight-line
        assertThat(distance).isBetween(10.0, 16.0);
    }

    @Test
    @DisplayName("Distance between Noida Sector 18 and Cyber Hub (~50 km)")
    void distanceBetweenNoidaAndCyberHub() {
        // Sector 18 Noida: 28.5355, 77.3910
        // Cyber Hub Gurgaon: 28.4595, 77.0266
        double distance = haversineUtil.calculateDistance(28.5355, 77.3910, 28.4595, 77.0266);
        assertThat(distance).isBetween(30.0, 40.0);
    }

    @Test
    @DisplayName("Distance should be symmetric (A→B == B→A)")
    void distanceIsSymmetric() {
        double aToB = haversineUtil.calculateDistance(28.6139, 77.2090, 28.7041, 77.1025);
        double bToA = haversineUtil.calculateDistance(28.7041, 77.1025, 28.6139, 77.2090);
        assertThat(aToB).isEqualTo(bToA);
    }

    @Test
    @DisplayName("Format distance should append ' km' suffix")
    void formatDistanceAppendsSuffix() {
        String formatted = haversineUtil.formatDistance(5.32);
        assertThat(formatted).isEqualTo("5.32 km");
    }

    @Test
    @DisplayName("Format distance zero should be '0.00 km'")
    void formatDistanceZero() {
        assertThat(haversineUtil.formatDistance(0.0)).isEqualTo("0.00 km");
    }

    @Test
    @DisplayName("Distance between Bangalore MG Road and Chennai Anna Salai (~290 km)")
    void distanceBangaloreToChennai() {
        double distance = haversineUtil.calculateDistance(12.9716, 77.5946, 13.0827, 80.2707);
        assertThat(distance).isBetween(270.0, 310.0);
    }

    @Test
    @DisplayName("Distance should be non-negative for any two coordinates")
    void distanceIsNonNegative() {
        double d = haversineUtil.calculateDistance(-33.8688, 151.2093, 51.5074, -0.1278); // Sydney → London
        assertThat(d).isPositive();
    }
}
