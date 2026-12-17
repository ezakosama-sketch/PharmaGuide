package com.pharmaguide360.utilities;

import com.pharmaguide360.exceptions.ValidationException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Password hashing helper based on PBKDF2 (HMAC-SHA256) with a random salt per user.
 */
public final class PasswordUtil {
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 65_536;
    private static final int KEY_LENGTH_BITS = 256;
    private static final int SALT_BYTES = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordUtil() {
    }

    /** Generates a new random salt encoded as Base64. */
    public static String generateSalt() {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    /** Hashes the password with the given Base64 salt and returns the Base64 hash. */
    public static String hashPassword(String password, String saltBase64) {
        if (password == null || password.isEmpty() || saltBase64 == null) {
            throw new ValidationException("Password and salt are required.");
        }
        PBEKeySpec spec = null;
        try {
            byte[] salt = Base64.getDecoder().decode(saltBase64);
            spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS);
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            return Base64.getEncoder().encodeToString(factory.generateSecret(spec).getEncoded());
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("Password hashing is not available on this JVM.", e);
        } finally {
            if (spec != null) {
                spec.clearPassword();
            }
        }
    }

    /** Verifies a password using a constant-time comparison. */
    public static boolean verifyPassword(String password, String saltBase64, String expectedHash) {
        if (password == null || password.isEmpty() || saltBase64 == null || expectedHash == null) {
            return false;
        }
        String actual = hashPassword(password, saltBase64);
        return MessageDigest.isEqual(actual.getBytes(StandardCharsets.UTF_8),
                expectedHash.getBytes(StandardCharsets.UTF_8));
    }
}
