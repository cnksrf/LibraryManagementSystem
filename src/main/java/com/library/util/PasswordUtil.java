package com.library.util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

// Handles application passwords for the USERS.PASSWORD_HASH column.
public final class PasswordUtil {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 600_000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordUtil() {
    }

    // Format: iterations:base64(salt):base64(key), 76 ASCII characters.
    public static String hashPassword(String password) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("A password is required.");
        }

        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] key = deriveKey(password, salt);
        try {
            Base64.Encoder encoder = Base64.getEncoder();
            return ITERATIONS + ":" + encoder.encodeToString(salt)
                    + ":" + encoder.encodeToString(key);
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }

    // Never use an iteration count supplied by an unchecked database value.
    public static boolean verifyPassword(String password, String storedHash) {
        if (password == null || password.isBlank()
                || storedHash == null || storedHash.length() > 255) {
            return false;
        }

        String[] parts = storedHash.split(":", -1);
        if (parts.length != 3 || !Integer.toString(ITERATIONS).equals(parts[0])) {
            return false;
        }

        byte[] salt;
        byte[] expected;
        try {
            salt = Base64.getDecoder().decode(parts[1]);
            expected = Base64.getDecoder().decode(parts[2]);
        } catch (IllegalArgumentException invalidBase64) {
            return false;
        }

        try {
            if (salt.length != SALT_BYTES || expected.length != KEY_BITS / 8) {
                return false;
            }
            Base64.Encoder encoder = Base64.getEncoder();
            if (!encoder.encodeToString(salt).equals(parts[1])
                    || !encoder.encodeToString(expected).equals(parts[2])) {
                return false;
            }

            byte[] actual = deriveKey(password, salt);
            try {
                return MessageDigest.isEqual(expected, actual);
            } finally {
                Arrays.fill(actual, (byte) 0);
            }
        } finally {
            Arrays.fill(expected, (byte) 0);
        }
    }

    private static byte[] deriveKey(String password, byte[] salt) {
        char[] chars = password.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(chars, salt, ITERATIONS, KEY_BITS);
        Arrays.fill(chars, '\0');
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("Cannot derive a password key.", error);
        } finally {
            spec.clearPassword();
        }
    }
}
