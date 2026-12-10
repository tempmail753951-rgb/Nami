package dev.sjaramillo.nemi.ui;

import android.content.Context;
import android.content.pm.PackageManager.NameNotFoundException;
import android.net.Uri;
import dev.sjaramillo.nemi.R;
import dev.sjaramillo.nemi.State;
import dev.sjaramillo.nemi.backup.AutoBackup;
import dev.sjaramillo.nemi.data.BodyProfile;
import dev.sjaramillo.nemi.data.EncryptedBackup;
import dev.sjaramillo.nemi.data.HealthConnectSyncCoordinator;
import dev.sjaramillo.nemi.data.HealthConnectSyncState;
import dev.sjaramillo.nemi.data.StepsCsv;
import dev.sjaramillo.nemi.data.StepsRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;

public final class SettingsViewModel {
    private final Context context;
    private final NemiPreferences preferences;
    private final StepsRepository steps;
    private final HealthConnectSyncCoordinator coordinator;
    private final BackupWork backup;
    private final String version;
    private final Runnable stopGoal;
    private final Runnable stopTheme;
    private final Runnable stopProfile;
    private final Runnable stopNotifications;
    private final Runnable stopBackupFolder;
    private final Runnable stopSync;
    private FileState file = new FileState(false, null);
    private boolean closed;
    final State<SettingsUiState> uiState;

    public SettingsViewModel(Context context, NemiPreferences preferences, StepsRepository steps,
            HealthConnectSyncCoordinator coordinator, Executor database, Executor documents) {
        this.context = context;
        this.preferences = preferences;
        this.steps = steps;
        this.coordinator = coordinator;
        this.backup = new BackupWork(database, documents);
        version = readVersion(context);
        uiState = new State<>(snapshot());
        stopGoal = preferences.goal.observe(ignored -> publish());
        stopTheme = preferences.theme.observe(ignored -> publish());
        stopProfile = preferences.profile.observe(ignored -> publish());
        stopNotifications = preferences.goalNotifications.observe(ignored -> publish());
        stopBackupFolder = preferences.autoBackupFolder.observe(ignored -> publish());
        stopSync = coordinator.observe(ignored -> publish());
    }

    void adjustGoal(int amount) {
        preferences.adjustGoal(amount);
    }

    void saveTheme(AppTheme theme) {
        preferences.setTheme(theme);
    }

    void adjustHeight(int amount) {
        preferences.adjustHeight(amount);
    }

    void adjustWeight(int amount) {
        preferences.adjustWeight(amount);
    }

    void setGoalNotifications(boolean enabled) {
        preferences.setGoalNotifications(enabled);
    }

    void exportEncrypted(Uri uri, char[] password) {
        if (!startFileOperation()) {
            Arrays.fill(password, '\0');
            return;
        }
        var operation = backup.exportFile(() -> steps.getAll(), totals -> {
            byte[] sealed = EncryptedBackup.encrypt(StepsCsv.encode(totals).getBytes(StandardCharsets.UTF_8), password);
            try (var output = context.getContentResolver().openOutputStream(uri)) {
                if (output == null) {
                    throw new IOException("Unable to open export destination");
                }
                output.write(sealed);
            }
            return context.getString(R.string.data_exported);
        });
        operation.whenComplete((message, failure) -> Arrays.fill(password, '\0'));
        finishFileOperation(operation);
    }

    void importEncrypted(Uri uri, char[] password) {
        if (!startFileOperation()) {
            Arrays.fill(password, '\0');
            return;
        }
        var operation = backup.importFile(() -> {
            try (var input = context.getContentResolver().openInputStream(uri)) {
                if (input == null) {
                    throw new IOException("Unable to open import source");
                }
                byte[] plain = EncryptedBackup.decrypt(input.readAllBytes(), password);
                return StepsCsv.decode(new String(plain, StandardCharsets.UTF_8));
            }
        }, decoded -> {
            steps.importDailySteps(decoded.dailySteps());
            return context.getString(R.string.entries_imported, decoded.dailySteps().size(),
                    decoded.ignoredRows());
        });
        operation.whenComplete((message, failure) -> Arrays.fill(password, '\0'));
        finishFileOperation(operation);
    }

    void enableAutoBackup(Uri folder) {
        preferences.setAutoBackup(folder.toString(), null);
        AutoBackup.schedule(context);
        if (!startFileOperation()) {
            return;
        }
        finishFileOperation(backup.exportFile(() -> Boolean.TRUE, ignored -> {
            AutoBackup.run(context, steps, preferences);
            return context.getString(R.string.auto_backup_done);
        }));
    }

    void disableAutoBackup() {
        AutoBackup.cancel(context);
        preferences.setAutoBackup(null, null);
    }

    void importCsv(Uri uri) {
        if (!startFileOperation()) {
            return;
        }
        finishFileOperation(backup.importFile(() -> {
            try (var input = context.getContentResolver().openInputStream(uri)) {
                if (input == null) {
                    throw new IOException("Unable to open import source");
                }
                return StepsCsv.decode(new String(input.readAllBytes(), StandardCharsets.UTF_8));
            }
        }, decoded -> {
            steps.importDailySteps(decoded.dailySteps());
            return context.getString(R.string.entries_imported, decoded.dailySteps().size(),
                    decoded.ignoredRows());
        }));
    }

    void exportCsv(Uri uri) {
        if (!startFileOperation()) {
            return;
        }
        finishFileOperation(backup.exportFile(() -> steps.getAll(), totals -> {
            String csv = StepsCsv.encode(totals);
            try (var output = context.getContentResolver().openOutputStream(uri)) {
                if (output == null) {
                    throw new IOException("Unable to open export destination");
                }
                output.write(csv.getBytes(StandardCharsets.UTF_8));
            }
            return context.getString(R.string.data_exported);
        }));
    }

    void dismissFileMessage() {
        file = new FileState(file.busy(), null);
        publish();
    }

    void close() {
        backup.close();
        closed = true;
        stopGoal.run();
        stopTheme.run();
        stopProfile.run();
        stopNotifications.run();
        stopBackupFolder.run();
        stopSync.run();
    }

    private boolean startFileOperation() {
        if (closed || file.busy()) {
            return false;
        }
        file = new FileState(true, null);
        publish();
        return true;
    }

    private void finishFileOperation(CompletableFuture<String> operation) {
        operation.whenCompleteAsync((message, failure) -> {
            if (closed) {
                return;
            }
            if (failure != null) {
                Throwable error = failure instanceof CompletionException ? failure.getCause() : failure;
                String detail = error.getLocalizedMessage();
                message = context.getString(R.string.error_file, detail == null ? "" : detail);
            }
            file = new FileState(false, message);
            publish();
        }, context.getMainExecutor());
    }

    private void publish() {
        uiState.set(snapshot());
    }

    private SettingsUiState snapshot() {
        return new SettingsUiState(preferences.goal.value(), preferences.theme.value(), file,
                version, coordinator.state(), preferences.profile.value(), preferences.goalNotifications.value(),
                preferences.autoBackupFolder.value() == null ? null
                        : AutoBackup.folderLabel(preferences.autoBackupFolder.value()),
                preferences.lastAutoBackupMillis());
    }

    private static String readVersion(Context context) {
        try {
            String version = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0).versionName;
            return version == null ? "" : version;
        } catch (NameNotFoundException error) {
            throw new IllegalStateException(error);
        }
    }
}

record FileState(boolean busy, String message) {}

record SettingsUiState(int goal, AppTheme theme, FileState file, String version,
        HealthConnectSyncState sync, BodyProfile profile, boolean goalNotifications,
        String autoBackupFolder, long lastAutoBackup) {}
