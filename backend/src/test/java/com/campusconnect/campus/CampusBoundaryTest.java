package com.campusconnect.campus;

import com.campusconnect.common.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import static org.junit.jupiter.api.Assertions.*;

@SpringJUnitConfig(CampusMap.class)
@TestPropertySource(properties = {"CAMPUS_SOUTH=-21", "CAMPUS_NORTH=-20", "CAMPUS_WEST=100", "CAMPUS_EAST=101"})
class CampusBoundaryTest {
    @Autowired CampusMap map;

    @Test void configuredRectangleAndItsEdgesAreSharedWithTheBrowser() {
        assertEquals(new CampusMap.Bounds(-21,-20,100,101), map.configuration().get("bounds"));
        assertDoesNotThrow(() -> map.validate(-21d,100d));
        assertDoesNotThrow(() -> map.validate(-20d,101d));
        assertDoesNotThrow(() -> map.validate(null,null));
    }

    @Test void rejectsPartialPinsAndPointsOutsideEachConfiguredEdge() {
        for (Double[] pin : new Double[][] {{null,100d},{-20d,null},{-21.001,100d},{-19.999,100d},
                {-20d,99.999},{-20d,101.001},{Double.NaN,100d},{-20d,Double.POSITIVE_INFINITY},{10.295,123.882}}) {
            assertEquals(400, assertThrows(ApiException.class, () -> map.validate(pin[0],pin[1])).status().value());
        }
    }

    @Test void invalidDeploymentBoundsFailAtStartup() {
        assertThrows(IllegalArgumentException.class, () -> new CampusMap.Bounds(10,9,100,101));
        assertThrows(IllegalArgumentException.class, () -> new CampusMap.Bounds(-91,90,100,101));
        assertThrows(IllegalArgumentException.class, () -> new CampusMap.Bounds(10,20,100,100));
        assertThrows(IllegalArgumentException.class, () -> new CampusMap.Bounds(10,20,100,181));
        assertThrows(IllegalArgumentException.class, () -> new CampusMap.Bounds(Double.NaN,20,100,101));
    }
}
