package dev.sjaramillo.nemi.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class BodyProfileTest {
    @Test public void givenProfileOutOfRange_whenCreated_thenValuesAreClamped() {
        // Given
        // When
        var profile = new BodyProfile(20, 900);

        // Then
        assertEquals(BodyProfile.MIN_HEIGHT, profile.heightCm());
        assertEquals(BodyProfile.MAX_WEIGHT, profile.weightKg());
    }

    @Test public void givenTenThousandSteps_whenEstimatingDistance_thenUsesHeightBasedStride() {
        // Given
        var profile = new BodyProfile(170, 70);

        // When
        double km = profile.distanceKm(10_000);

        // Then
        assertEquals(7.055, km, 0.001);
    }

    @Test public void givenTenThousandSteps_whenEstimatingEnergy_thenUsesWeightAndDistance() {
        // Given
        var profile = new BodyProfile(170, 70);

        // When
        double kcal = profile.activeKcal(10_000);

        // Then
        assertEquals(246.9, kcal, 0.1);
    }

    @Test public void givenFasterSpeed_whenReadingStride_thenStepsGetLongerWithinBounds() {
        // Given
        var profile = new BodyProfile(180, 75);

        // When
        double slow = profile.strideMeters(0.5);
        double walk = profile.strideMeters(1.3);
        double run = profile.strideMeters(3.0);
        double sprint = profile.strideMeters(12.0);

        // Then
        assertTrue(slow < walk && walk < run);
        assertEquals(1.8 * 0.35, slow, 1e-9);
        assertEquals(1.8 * 0.415, walk, 1e-9);
        assertEquals(1.8 * 0.75, sprint, 1e-9);
    }

    @Test public void givenNegativeSteps_whenEstimating_thenNothingIsCounted() {
        // Given
        var profile = BodyProfile.DEFAULT;

        // When
        double km = profile.distanceKm(-5);

        // Then
        assertEquals(0.0, km, 0.0);
    }
}
