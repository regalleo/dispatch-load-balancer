package com.dispatch.loadbalancer.util;

import org.springframework.stereotype.Component;

/**
 * Utility class for Haversine formula — calculates great-circle distance
 * between two lat/lon points on Earth's surface.
 */
@Component
public class HaversineUtil {

    private static final double EARTH_RADIUS_KM = 6371.0;

    /**
     * Calculates the distance in kilometres between two geographic coordinates
     * using the Haversine formula.
     *
     * @param lat1 latitude of point 1 (degrees)
     * @param lon1 longitude of point 1 (degrees)
     * @param lat2 latitude of point 2 (degrees)
     * @param lon2 longitude of point 2 (degrees)
     * @return distance in kilometres (rounded to 2 decimal places)
     */
    public double calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        double distance = EARTH_RADIUS_KM * c;

        return Math.round(distance * 100.0) / 100.0;
    }

    /**
     * Formats a distance value as a human-readable string, e.g. "5.32 km".
     */
    public String formatDistance(double distanceKm) {
        return String.format("%.2f km", distanceKm);
    }
}
