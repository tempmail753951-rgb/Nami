package dev.sjaramillo.nemi.data;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.Test;

public final class EncryptedBackupTest {
    private static final byte[] CSV = "20000,8123\n20001,9000\n".getBytes(StandardCharsets.UTF_8);

    @Test public void givenCorrectPassword_whenRoundTripping_thenOriginalBytesReturn() throws Exception {
        // Given
        char[] password = "correct horse".toCharArray();

        // When
        byte[] sealed = EncryptedBackup.encrypt(CSV, password);
        byte[] opened = EncryptedBackup.decrypt(sealed, password);

        // Then
        assertTrue(EncryptedBackup.isEncrypted(sealed));
        assertArrayEquals(CSV, opened);
    }

    @Test public void givenSamePlaintext_whenEncryptedTwice_thenOutputsDiffer() throws Exception {
        // Given
        char[] password = "pw".toCharArray();

        // When
        byte[] first = EncryptedBackup.encrypt(CSV, password);
        byte[] second = EncryptedBackup.encrypt(CSV, password);

        // Then
        assertFalse(java.util.Arrays.equals(first, second));
    }

    @Test public void givenWrongPassword_whenDecrypting_thenItFailsWithoutPlaintext() throws Exception {
        // Given
        byte[] sealed = EncryptedBackup.encrypt(CSV, "right".toCharArray());

        // When
        var error = assertThrows(IOException.class, () -> EncryptedBackup.decrypt(sealed, "wrong".toCharArray()));

        // Then
        assertTrue(error.getMessage().contains("Wrong password"));
    }

    @Test public void givenTamperedCiphertext_whenDecrypting_thenItFails() throws Exception {
        // Given
        byte[] sealed = EncryptedBackup.encrypt(CSV, "pw".toCharArray());
        sealed[sealed.length - 1] ^= 1;

        // When
        // Then
        assertThrows(IOException.class, () -> EncryptedBackup.decrypt(sealed, "pw".toCharArray()));
    }

    @Test public void givenTamperedHeader_whenDecrypting_thenItFails() throws Exception {
        // Given
        byte[] sealed = EncryptedBackup.encrypt(CSV, "pw".toCharArray());
        sealed[EncryptedBackup.MAGIC.length + 4] ^= 1;

        // When
        // Then
        assertThrows(IOException.class, () -> EncryptedBackup.decrypt(sealed, "pw".toCharArray()));
    }

    @Test public void givenPlainCsv_whenCheckingFormat_thenItIsNotTreatedAsEncrypted() {
        // Given
        // When
        // Then
        assertFalse(EncryptedBackup.isEncrypted(CSV));
        assertThrows(IOException.class, () -> EncryptedBackup.decrypt(CSV, "pw".toCharArray()));
    }
}
