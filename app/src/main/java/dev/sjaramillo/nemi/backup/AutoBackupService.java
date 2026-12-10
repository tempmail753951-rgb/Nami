package dev.sjaramillo.nemi.backup;

import android.app.job.JobParameters;
import android.app.job.JobService;
import dev.sjaramillo.nemi.NemiApplication;
import java.io.IOException;

public final class AutoBackupService extends JobService {
    @Override public boolean onStartJob(JobParameters parameters) {
        var app = (NemiApplication) getApplication();
        new Thread(() -> {
            boolean retry = false;
            try {
                AutoBackup.run(this, app.steps(), app.preferences());
            } catch (IOException | RuntimeException error) {
                retry = true;
            }
            jobFinished(parameters, retry);
        }, "nemi-auto-backup").start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters parameters) {
        return true;
    }
}
