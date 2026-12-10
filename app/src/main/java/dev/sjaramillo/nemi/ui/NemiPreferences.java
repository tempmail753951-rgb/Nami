package dev.sjaramillo.nemi.ui;

import android.content.SharedPreferences;
import dev.sjaramillo.nemi.State;
import dev.sjaramillo.nemi.data.BodyProfile;

/**
 * Local settings. Booleans are stored as ints and longs as strings so the store only needs
 * getInt, getString, putInt and putString.
 */
public final class NemiPreferences {
    static final int DEFAULT_GOAL = 10_000;
    private final SharedPreferences preferences;
    final State<Integer> goal;
    final State<AppTheme> theme;
    final State<BodyProfile> profile;
    final State<Boolean> goalNotifications;
    final State<String> autoBackupFolder;

    public NemiPreferences(SharedPreferences preferences) {
        this.preferences = preferences;
        goal = new State<>(preferences.getInt("goal", DEFAULT_GOAL));
        theme = new State<>(AppTheme.fromPreference(preferences.getString("theme", null)));
        profile = new State<>(new BodyProfile(
                preferences.getInt("heightCm", BodyProfile.DEFAULT.heightCm()),
                preferences.getInt("weightKg", BodyProfile.DEFAULT.weightKg())));
        goalNotifications = new State<>(preferences.getInt("goalNotifications", 0) != 0);
        autoBackupFolder = new State<>(preferences.getString("autoBackupFolder", null));
    }

    void adjustGoal(int amount) {
        int value = adjustGoal(goal.value(), amount);
        if (value != goal.value()) {
            preferences.edit().putInt("goal", value).apply();
            goal.set(value);
        }
    }

    void setTheme(AppTheme value) {
        preferences.edit().putString("theme", value.preferenceValue()).apply();
        theme.set(value);
    }

    public BodyProfile bodyProfile() {
        return profile.value();
    }

    void adjustHeight(int amount) {
        saveProfile(profile.value().withHeight(profile.value().heightCm() + amount));
    }

    void adjustWeight(int amount) {
        saveProfile(profile.value().withWeight(profile.value().weightKg() + amount));
    }

    private void saveProfile(BodyProfile next) {
        if (!next.equals(profile.value())) {
            preferences.edit().putInt("heightCm", next.heightCm()).putInt("weightKg", next.weightKg()).apply();
            profile.set(next);
        }
    }

    void setGoalNotifications(boolean enabled) {
        preferences.edit().putInt("goalNotifications", enabled ? 1 : 0).apply();
        goalNotifications.set(enabled);
    }

    /** Epoch day of the last goal notification, or -1. */
    long lastGoalNotificationDay() {
        return readLong("lastGoalNotificationDay", -1);
    }

    void setLastGoalNotificationDay(long day) {
        preferences.edit().putString("lastGoalNotificationDay", Long.toString(day)).apply();
    }

    public String autoBackupFile() {
        return preferences.getString("autoBackupFile", null);
    }

    public String autoBackupFolderUri() {
        return autoBackupFolder.value();
    }

    public void setAutoBackup(String folderUri, String fileUri) {
        preferences.edit().putString("autoBackupFolder", folderUri).putString("autoBackupFile", fileUri).apply();
        autoBackupFolder.set(folderUri);
    }

    public void setAutoBackupFile(String fileUri) {
        preferences.edit().putString("autoBackupFile", fileUri).apply();
    }

    public long lastAutoBackupMillis() {
        return readLong("lastAutoBackupMillis", 0);
    }

    public void setLastAutoBackupMillis(long millis) {
        preferences.edit().putString("lastAutoBackupMillis", Long.toString(millis)).apply();
    }

    private long readLong(String key, long fallback) {
        String value = preferences.getString(key, null);
        try {
            return value == null ? fallback : Long.parseLong(value);
        } catch (NumberFormatException error) {
            return fallback;
        }
    }

    static int adjustGoal(int goal, int amount) {
        return Math.max(1, Math.min(100_000, goal + amount));
    }
}
