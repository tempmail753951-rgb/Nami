package dev.sjaramillo.nemi.backup;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class AutoBackupTest {
    @Test public void givenTreeUri_whenLabelling_thenShowsTheFolderPath() {
        // Given
        String uri = "content://com.android.externalstorage.documents/tree/primary%3ABackups%2FNemi";

        // When
        String label = AutoBackup.folderLabel(uri);

        // Then
        assertEquals("Backups/Nemi", label);
    }

    @Test public void givenStorageRoot_whenLabelling_thenFallsBackToAReadableName() {
        // Given
        String uri = "content://com.android.externalstorage.documents/tree/primary%3A";

        // When
        String label = AutoBackup.folderLabel(uri);

        // Then
        assertEquals("Storage root", label);
    }
}
