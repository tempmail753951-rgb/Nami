package dev.sjaramillo.nemi.data;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Password-protected backup container: AES-256-GCM with a PBKDF2-HMAC-SHA256 key.
 *
 * <p>Layout: magic (8) | iterations (4) | salt (16) | iv (12) | ciphertext and tag. The header is
 * authenticated, so editing it makes decryption fail. Uses only platform crypto.
 */
public final class EncryptedBackup {
    static final byte[] MAGIC = "NEMIENC1".getBytes(StandardCharsets.US_ASCII);
    static final int ITERATIONS = 200_000;
    private static final int SALT = 16;
    private static final int IV = 12;
    private static final int HEADER = MAGIC.length + 4 + SALT + IV;
    private static final int MAX_ITERATIONS = 5_000_000;

    private EncryptedBackup() {}

    public static String fileName(java.time.LocalDate date) {
        return "Nemi_" + date + ".nemi";
    }

    public static boolean isEncrypted(byte[] data) {
        return data.length >= HEADER && Arrays.equals(Arrays.copyOf(data, MAGIC.length), MAGIC);
    }

    public static byte[] encrypt(byte[] plain, char[] password) throws GeneralSecurityException {
        var random = new SecureRandom();
        byte[] salt = new byte[SALT];
        byte[] iv = new byte[IV];
        random.nextBytes(salt);
        random.nextBytes(iv);
        byte[] header = header(ITERATIONS, salt, iv);
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt, ITERATIONS), new GCMParameterSpec(128, iv));
        cipher.updateAAD(header);
        byte[] body = cipher.doFinal(plain);
        return ByteBuffer.allocate(header.length + body.length).put(header).put(body).array();
    }

    public static byte[] decrypt(byte[] data, char[] password) throws IOException, GeneralSecurityException {
        if (!isEncrypted(data)) {
            throw new IOException("This file is not an encrypted Nemi backup");
        }
        var buffer = ByteBuffer.wrap(data);
        buffer.position(MAGIC.length);
        int iterations = buffer.getInt();
        if (iterations < 1 || iterations > MAX_ITERATIONS) {
            throw new IOException("This encrypted backup is damaged");
        }
        byte[] salt = new byte[SALT];
        byte[] iv = new byte[IV];
        buffer.get(salt);
        buffer.get(iv);
        byte[] header = Arrays.copyOf(data, HEADER);
        try {
            var cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(password, salt, iterations), new GCMParameterSpec(128, iv));
            cipher.updateAAD(header);
            return cipher.doFinal(data, HEADER, data.length - HEADER);
        } catch (AEADBadTagException wrong) {
            throw new IOException("Wrong password, or the backup is damaged");
        }
    }

    private static byte[] header(int iterations, byte[] salt, byte[] iv) {
        return ByteBuffer.allocate(HEADER).put(MAGIC).putInt(iterations).put(salt).put(iv).array();
    }

    private static SecretKeySpec key(char[] password, byte[] salt, int iterations)
            throws GeneralSecurityException {
        var spec = new PBEKeySpec(password, salt, iterations, 256);
        try {
            byte[] bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return new SecretKeySpec(bytes, "AES");
        } finally {
            spec.clearPassword();
        }
    }
}
