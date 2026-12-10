package dev.sjaramillo.nemi.data;

/**
 * Height and weight used for local distance and energy estimates. Nothing here leaves the device.
 *
 * <p>Walking stride is about 0.415 of body height. Net (active) walking energy is about
 * 0.5 kcal per kilogram per kilometre.
 */
public record BodyProfile(int heightCm, int weightKg) {
    public static final int MIN_HEIGHT = 100;
    public static final int MAX_HEIGHT = 230;
    public static final int MIN_WEIGHT = 30;
    public static final int MAX_WEIGHT = 250;
    public static final BodyProfile DEFAULT = new BodyProfile(170, 70);
    private static final double WALKING_STRIDE_RATIO = 0.415;
    private static final double NET_KCAL_PER_KG_KM = 0.5;

    public BodyProfile {
        heightCm = Math.max(MIN_HEIGHT, Math.min(MAX_HEIGHT, heightCm));
        weightKg = Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, weightKg));
    }

    public BodyProfile withHeight(int value) {
        return new BodyProfile(value, weightKg);
    }

    public BodyProfile withWeight(int value) {
        return new BodyProfile(heightCm, value);
    }

    /** Typical walking step length in metres. */
    public double strideMeters() {
        return heightCm / 100.0 * WALKING_STRIDE_RATIO;
    }

    /** Step length in metres at a given speed. Faster movement means longer steps. */
    public double strideMeters(double speedMetersPerSecond) {
        double ratio = WALKING_STRIDE_RATIO + (speedMetersPerSecond - 1.3) * 0.14;
        return heightCm / 100.0 * Math.max(0.35, Math.min(0.75, ratio));
    }

    public double distanceKm(long steps) {
        return Math.max(steps, 0) * strideMeters() / 1000.0;
    }

    public double activeKcal(long steps) {
        return distanceKm(steps) * weightKg * NET_KCAL_PER_KG_KM;
    }
}
