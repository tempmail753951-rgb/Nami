package dev.sjaramillo.nemi.walk;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import dev.sjaramillo.nemi.data.BodyProfile;
import org.junit.Test;

public final class WalkTrackTest {
    // About 1.4 m per 0.0000126 degrees of latitude... use 1 degree latitude = 111,195 m.
    private static final double METERS_PER_DEGREE = 111_195.0;

    private static double lat(double meters) {
        return 12.0 + meters / METERS_PER_DEGREE;
    }

    @Test public void givenSteadyWalk_whenFixesArrive_thenDistanceStepsAndEnergyAccumulate() {
        // Given
        var track = new WalkTrack(new BodyProfile(170, 70));

        // When
        for (int second = 0; second <= 600; second += 5) {
            track.add(lat(second * 1.4), 77.0, second * 1000L, 5f);
        }

        // Then
        assertEquals(840.0, track.distanceMeters(), 3.0);
        assertTrue(track.steps() > 1000 && track.steps() < 1400);
        assertTrue(track.kcal() > 20 && track.kcal() < 50);
    }

    @Test public void givenPoorAccuracyFix_whenAdded_thenItIsIgnored() {
        // Given
        var track = new WalkTrack(BodyProfile.DEFAULT);
        track.add(lat(0), 77.0, 0, 5f);

        // When
        boolean accepted = track.add(lat(50), 77.0, 10_000, 60f);

        // Then
        assertFalse(accepted);
        assertEquals(0.0, track.distanceMeters(), 0.0);
    }

    @Test public void givenStandingStillJitter_whenFixesArrive_thenNoDistanceAccumulates() {
        // Given
        var track = new WalkTrack(BodyProfile.DEFAULT);

        // When
        for (int second = 0; second < 120; second += 2) {
            track.add(lat((second % 4) * 0.5), 77.0, second * 1000L, 8f);
        }

        // Then
        assertEquals(0.0, track.distanceMeters(), 0.0);
    }

    @Test public void givenVehicleSpeedJump_whenAdded_thenSegmentIsSkipped() {
        // Given
        var track = new WalkTrack(BodyProfile.DEFAULT);
        track.add(lat(0), 77.0, 0, 5f);

        // When
        track.add(lat(500), 77.0, 10_000, 5f);

        // Then
        assertEquals(0.0, track.distanceMeters(), 0.0);
    }

    @Test public void givenFasterPace_whenEstimatingEnergy_thenMetRisesWithSpeed() {
        // Given
        // When
        double walk = WalkTrack.met(1.4);
        double jog = WalkTrack.met(2.7);
        double beyondTable = WalkTrack.met(9.0);

        // Then
        assertTrue(walk > 3.4 && walk < 4.0);
        assertTrue(jog > walk);
        assertEquals(14.5, beyondTable, 0.0);
    }

    @Test public void givenKnownCoordinates_whenMeasuring_thenHaversineMatchesExpectedDistance() {
        // Given
        // When
        double meters = WalkTrack.distance(12.0, 77.0, 12.0 + 1.0 / 111.195, 77.0);

        // Then
        assertEquals(1000.0, meters, 2.0);
    }
}
