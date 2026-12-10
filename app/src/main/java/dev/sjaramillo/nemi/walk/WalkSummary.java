package dev.sjaramillo.nemi.walk;

public record WalkSummary(long startMillis, long durationMillis, double distanceMeters, long steps,
        double kcal) {}
