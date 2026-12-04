package me.obbyaddons.hotspot;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotspotTrailTest {

    @Test
    void needsFourDistinctNearbySamples() {
        HotspotTrail trail = new HotspotTrail(new Vec3(0, 70, 0));
        assertFalse(trail.add(new Vec3(50, 70, 0)));
        assertFalse(trail.add(new Vec3(Double.NaN, 70, 0)));
        assertTrue(trail.add(new Vec3(1, 70, 0)));
        assertTrue(trail.add(new Vec3(2, 70, 0)));
        assertFalse(trail.add(new Vec3(1.001, 70, 0)));
        assertFalse(trail.add(new Vec3(6, 70, 0)));
        assertTrue(trail.add(new Vec3(3, 70, 0)));
        assertNull(trail.estimate());
        assertTrue(trail.add(new Vec3(4, 70, 0)));
        assertNotNull(trail.estimate());
    }

    @Test
    void extrapolatesAStraightTrailInWorldCoordinates() {
        Vec3 origin = new Vec3(-95.5, 72, 110);
        HotspotTrail trail = new HotspotTrail(origin);
        for (int i = 0; i < 6; i++) {
            assertTrue(trail.add(origin.add(0, 0, -0.8 * i)));
        }

        assertVector(origin.add(0, 0, -3 * Math.sqrt(7)), trail.estimate());
    }

    @Test
    void extrapolatesAnExactCubicWithAdditionalSamples() {
        Vec3 origin = new Vec3(400, 80, -130);
        HotspotTrail trail = new HotspotTrail(origin);
        for (int i = 0; i < 7; i++) {
            assertTrue(trail.add(cubic(origin, i)));
            if (i >= 3) {
                assertVector(cubic(origin, 3 * Math.sqrt(7) / 0.8), trail.estimate());
            }
        }
    }

    @Test
    void rejectsAZeroInitialTangentAndAnExtremeExtrapolation() {
        HotspotTrail stationaryStart = new HotspotTrail(Vec3.ZERO);
        HotspotTrail excessive = new HotspotTrail(Vec3.ZERO);
        for (int i = 0; i < 4; i++) {
            assertTrue(stationaryStart.add(new Vec3(0.05 * i * i * i, 0, 0)));
            assertTrue(excessive.add(new Vec3(0.05 * i, 0, 0.05 * i * i * i)));
        }
        assertNull(stationaryStart.estimate());
        assertNull(excessive.estimate());
    }

    @Test
    void packetCoordinatesUseTheSameFilteringAndEstimateAsVectorSamples() {
        var eye = new Vec3(100, 72, -100);
        var vectors = new HotspotTrail(eye);
        var coordinates = new HotspotTrail(eye);
        for (int index = 0; index < 70; index++) {
            Vec3 point = eye.add(index * .75, index * .02, index * .05);
            assertEquals(vectors.add(point), coordinates.add(point.x, point.y, point.z));
            assertFalse(coordinates.add(point.x, point.y, point.z));
        }
        assertEquals(64, coordinates.size());
        assertEquals(vectors.estimate(), coordinates.estimate());
        assertFalse(new HotspotTrail(eye).add(Double.POSITIVE_INFINITY, eye.y, eye.z));
    }

    private static Vec3 cubic(Vec3 origin, double t) {
        return origin.add(0.8 * t, 0.02 * t * t, 0.005 * t * t * t);
    }

    private static void assertVector(Vec3 expected, Vec3 actual) {
        assertNotNull(actual);
        assertEquals(expected.x, actual.x, 1e-5);
        assertEquals(expected.y, actual.y, 1e-5);
        assertEquals(expected.z, actual.z, 1e-5);
    }
}
