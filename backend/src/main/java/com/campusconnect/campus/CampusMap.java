package com.campusconnect.campus;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CampusMap {
    record Bounds(double south, double north, double west, double east) {
        Bounds {
            if (!(south >= -90 && south < north && north <= 90
                    && west >= -180 && west < east && east <= 180)) {
                throw new IllegalArgumentException("Campus bounds must form an ordered geographic rectangle.");
            }
        }

        boolean contains(double latitude, double longitude) {
            return latitude >= south && latitude <= north && longitude >= west && longitude <= east;
        }
    }

    private final Bounds bounds;
    private final String browserKey;
    private final String mapId;

    CampusMap(@Value("${CAMPUS_SOUTH:10.292}") double south, @Value("${CAMPUS_NORTH:10.299}") double north,
              @Value("${CAMPUS_WEST:123.877}") double west, @Value("${CAMPUS_EAST:123.885}") double east,
              @Value("${GOOGLE_MAPS_API_KEY:}") String browserKey, @Value("${GOOGLE_MAP_ID:DEMO_MAP_ID}") String mapId) {
        this.bounds = new Bounds(south, north, west, east);
        this.browserKey = browserKey;
        this.mapId = mapId;
    }

    @GetMapping("/api/campus/map")
    public Map<String,Object> configuration() {
        return Map.of("bounds", bounds, "center", Map.of("lat", (bounds.south + bounds.north) / 2,
                "lng", (bounds.west + bounds.east) / 2), "key", browserKey, "mapId", mapId);
    }

    void validate(Double latitude, Double longitude) {
        if (latitude == null && longitude == null) return;
        if (latitude == null || longitude == null || !bounds.contains(latitude, longitude)) {
            throw CampusData.invalid("Choose a point inside the configured campus area.");
        }
    }
}
