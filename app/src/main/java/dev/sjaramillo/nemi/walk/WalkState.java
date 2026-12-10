package dev.sjaramillo.nemi.walk;

/** What the walk card shows. {@code last} is the most recent finished walk, if any. */
public record WalkState(boolean active, boolean hasFix, long durationMillis, double distanceMeters,
        long steps, double kcal, WalkSummary last) {
    public static final WalkState IDLE = new WalkState(false, false, 0, 0, 0, 0, null);
}
