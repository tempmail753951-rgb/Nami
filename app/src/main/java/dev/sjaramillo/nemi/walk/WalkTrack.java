package dev.sjaramillo.nemi.walk;

import dev.sjaramillo.nemi.data.BodyProfile;

/**
 * Accumulates GPS fixes into distance, estimated steps and active energy. Pure Java, so it is
 * deterministic and unit-testable. Poor fixes, GPS jitter and vehicle-speed jumps are dropped.
 */
public final class WalkTrack {
    static final float MAX_ACCURACY_METERS = 25f;
    static final double MIN_SEGMENT_METERS = 3.0;
    static final double MAX_SPEED = 7.0;
    // Compendium of Physical Activities: speed in m/s -> MET for walking and running.
    private static final double[][] MET = {{0, 1.0}, {0.89, 2.8}, {1.34, 3.5}, {1.56, 4.3}, {1.79, 5.0},
            {2.2, 8.3}, {2.68, 9.8}, {3.13, 11.0}, {3.58, 11.8}, {4.02, 12.8}, {4.47, 14.5}};

    private final BodyProfile profile;
    private boolean hasPoint;
    private double lastLatitude;
    private double lastLongitude;
    private long lastMillis;
    private double distanceMeters;
    private double steps;
    private double kcal;

    public WalkTrack(BodyProfile profile) {
        this.profile = profile;
    }

    /** Returns whether the fix extended the track. */
    public boolean add(double latitude, double longitude, long timeMillis, float accuracyMeters) {
        if (accuracyMeters > MAX_ACCURACY_METERS) {
            return false;
        }
        if (!hasPoint) {
            remember(latitude, longitude, timeMillis);
            hasPoint = true;
            return true;
        }
        double seconds = (timeMillis - lastMillis) / 1000.0;
        if (seconds <= 0) {
            return false;
        }
        double meters = distance(lastLatitude, lastLongitude, latitude, longitude);
        if (meters < MIN_SEGMENT_METERS) {
            return false;
        }
        double speed = meters / seconds;
        remember(latitude, longitude, timeMillis);
        if (speed > MAX_SPEED) {
            return false;
        }
        distanceMeters += meters;
        steps += meters / profile.strideMeters(speed);
        kcal += Math.max(0, met(speed) - 1) * profile.weightKg() * seconds / 3600.0;
        return true;
    }

    public double distanceMeters() {
        return distanceMeters;
    }

    public long steps() {
        return Math.round(steps);
    }

    public double kcal() {
        return kcal;
    }

    static double met(double speed) {
        if (speed >= MET[MET.length - 1][0]) {
            return MET[MET.length - 1][1];
        }
        for (int index = 1; index < MET.length; index++) {
            if (speed <= MET[index][0]) {
                double span = MET[index][0] - MET[index - 1][0];
                double share = (speed - MET[index - 1][0]) / span;
                return MET[index - 1][1] + share * (MET[index][1] - MET[index - 1][1]);
            }
        }
        return MET[MET.length - 1][1];
    }

    static double distance(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * 6_371_000.0 * Math.asin(Math.min(1, Math.sqrt(a)));
    }

    private void remember(double latitude, double longitude, long timeMillis) {
        lastLatitude = latitude;
        lastLongitude = longitude;
        lastMillis = timeMillis;
    }
}
