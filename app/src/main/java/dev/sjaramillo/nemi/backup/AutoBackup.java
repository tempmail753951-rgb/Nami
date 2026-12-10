package dev.sjaramillo.nemi.backup;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.provider.DocumentsContract;
import dev.sjaramillo.nemi.data.StepsCsv;
import dev.sjaramillo.nemi.data.StepsRepository;
import dev.sjaramillo.nemi.ui.NemiPreferences;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * Daily CSV backup into a folder the person picked with the system file picker. The same file
 * is overwritten each time, and nothing is sent anywhere.
 */
public final class AutoBackup {
    private static final int JOB_ID = 41;
    private static final String FILE_NAME = "Nemi_auto-backup.csv";

    private AutoBackup() {}

    public static void schedule(Context context) {
        var scheduler = context.getSystemService(JobScheduler.class);
        if (scheduler.getPendingJob(JOB_ID) != null) {
            return;
        }
        scheduler.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(context, AutoBackupService.class))
                .setPeriodic(TimeUnit.DAYS.toMillis(1))
                .setPersisted(true)
                .setRequiresBatteryNotLow(true)
                .build());
    }

    public static void cancel(Context context) {
        context.getSystemService(JobScheduler.class).cancel(JOB_ID);
    }

    /** Writes the current totals now. A no-op when no folder is chosen. */
    public static void run(Context context, StepsRepository steps, NemiPreferences preferences)
            throws IOException {
        String folder = preferences.autoBackupFolderUri();
        if (folder == null) {
            return;
        }
        byte[] bytes = StepsCsv.encode(steps.getAll()).getBytes(StandardCharsets.UTF_8);
        ContentResolver resolver = context.getContentResolver();
        String existing = preferences.autoBackupFile();
        if (existing != null && write(resolver, Uri.parse(existing), bytes)) {
            preferences.setLastAutoBackupMillis(System.currentTimeMillis());
            return;
        }
        Uri tree = Uri.parse(folder);
        Uri parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
        Uri created = DocumentsContract.createDocument(resolver, parent, "text/csv", FILE_NAME);
        if (created == null || !write(resolver, created, bytes)) {
            throw new IOException("Unable to write to the backup folder");
        }
        preferences.setAutoBackupFile(created.toString());
        preferences.setLastAutoBackupMillis(System.currentTimeMillis());
    }

    /** A readable name for a picked folder, taken from its tree URI without touching the provider. */
    public static String folderLabel(String treeUri) {
        int marker = treeUri.indexOf("/tree/");
        String id = marker < 0 ? treeUri : treeUri.substring(marker + "/tree/".length());
        try {
            id = java.net.URLDecoder.decode(id, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException error) {
            // Keep the raw value when it is not valid percent-encoding.
        }
        int colon = id.lastIndexOf(':');
        String path = colon < 0 ? id : id.substring(colon + 1);
        return path.isEmpty() ? "Storage root" : path;
    }

    private static boolean write(ContentResolver resolver, Uri file, byte[] bytes) {
        try (OutputStream output = resolver.openOutputStream(file, "wt")) {
            if (output == null) {
                return false;
            }
            output.write(bytes);
            return true;
        } catch (IOException | SecurityException | IllegalArgumentException error) {
            return false;
        }
    }
}
