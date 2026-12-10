package dev.sjaramillo.nemi;

import android.app.Application;
import dev.sjaramillo.nemi.backup.AutoBackup;
import dev.sjaramillo.nemi.data.HealthConnectSyncCoordinator;
import dev.sjaramillo.nemi.data.NemiDatabase;
import dev.sjaramillo.nemi.data.PhoneStepsDataSource;
import dev.sjaramillo.nemi.data.StepsRepository;
import dev.sjaramillo.nemi.ui.GoalNotifier;
import dev.sjaramillo.nemi.ui.HomeViewModel;
import dev.sjaramillo.nemi.ui.NemiPreferences;
import dev.sjaramillo.nemi.ui.SettingsViewModel;
import dev.sjaramillo.nemi.walk.WalkSession;
import dev.sjaramillo.nemi.walk.WalkStore;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class NemiApplication extends Application {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ExecutorService documents = Executors.newSingleThreadExecutor();
    private StepsRepository steps;
    private NemiPreferences preferences;
    private PhoneStepsDataSource phoneSteps;
    private HealthConnectSyncCoordinator healthConnect;
    private WalkSession walk;

    @Override public void onCreate() {
        super.onCreate();
        var main = getMainExecutor();
        steps = new StepsRepository(new NemiDatabase(this), main);
        preferences = new NemiPreferences(getSharedPreferences("nemi", MODE_PRIVATE));
        phoneSteps = new PhoneStepsDataSource(this);
        healthConnect = new HealthConnectSyncCoordinator(phoneSteps, steps, worker, main);
        walk = new WalkSession(new WalkStore(this), preferences::bodyProfile, worker, main);
        if (preferences.autoBackupFolderUri() != null) {
            AutoBackup.schedule(this);
        }
    }

    public StepsRepository steps() {
        return steps;
    }

    public NemiPreferences preferences() {
        return preferences;
    }

    public WalkSession walk() {
        return walk;
    }

    public HomeViewModel createHomeViewModel() {
        return new HomeViewModel(preferences, steps, healthConnect, worker, getMainExecutor(),
                phoneSteps::readHourlySteps, walk.state, count -> GoalNotifier.post(this, count));
    }

    public SettingsViewModel createSettingsViewModel() {
        return new SettingsViewModel(this, preferences, steps, healthConnect, worker, documents);
    }
}
