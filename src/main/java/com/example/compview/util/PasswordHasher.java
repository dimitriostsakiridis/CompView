package com.example.compview.util;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * Επαλήθευση κωδικών πρόσβασης για τη στήλη {@code app_user.password_hash}.
 *
 * <p>Υποστηρίζονται, με σειρά προτεραιότητας:</p>
 * <ol>
 *   <li>{@code {sha256}<hex>} — μορφή που παράγει η {@link #hash(String)}.</li>
 *   <li>σκέτο SHA-256 hex (64 χαρακτήρες).</li>
 *   <li>bcrypt ({@code $2a$/$2b$/$2y$}) — μόνο αν υπάρχει βιβλιοθήκη bcrypt στο classpath
 *       (π.χ. {@code org.mindrot.jbcrypt.BCrypt}), μέσω reflection ώστε να μην απαιτείται
 *       compile-time εξάρτηση.</li>
 *   <li>plain text (legacy/seed) — για συμβατότητα με παλιές εγγραφές.</li>
 * </ol>
 *
 * <p>Τα seed δεδομένα περιέχουν {@code $2a$10$PLACEHOLDER...} hashes. Αυτά
 * αναγνωρίζονται από την {@link #isPlaceholder(String)} και ενεργοποιούν τη ροή
 * «πρώτης σύνδεσης» του {@code AuthService}: το πρώτο επιτυχές login αντικαθιστά
 * το placeholder με πραγματικό SHA-256 hash του κωδικού που πληκτρολογήθηκε.</p>
 */
public final class PasswordHasher {

    private static final String SHA256_PREFIX = "{sha256}";

    private PasswordHasher() {
    }

    /** Παράγει {@code {sha256}<hex>} για αποθήκευση στο {@code password_hash}. */
    public static String hash(String rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("Ο κωδικός δεν μπορεί να είναι null.");
        }
        return SHA256_PREFIX + sha256Hex(rawPassword);
    }

    /** {@code true} όταν το αποθηκευμένο hash είναι placeholder των seed δεδομένων. */
    public static boolean isPlaceholder(String storedHash) {
        if (storedHash == null || storedHash.isBlank()) {
            return true;
        }
        return storedHash.toUpperCase(Locale.ROOT).contains("PLACEHOLDER");
    }

    /** Ελέγχει τον κωδικό που πληκτρολογήθηκε σε σχέση με το αποθηκευμένο hash. */
    public static boolean matches(String rawPassword, String storedHash) {
        if (rawPassword == null || storedHash == null) {
            return false;
        }
        String stored = storedHash.trim();
        if (stored.isEmpty() || isPlaceholder(stored)) {
            return false;
        }

        if (stored.regionMatches(true, 0, SHA256_PREFIX, 0, SHA256_PREFIX.length())) {
            return constantTimeEquals(sha256Hex(rawPassword),
                    stored.substring(SHA256_PREFIX.length()).trim());
        }
        if (stored.startsWith("$2a$") || stored.startsWith("$2b$") || stored.startsWith("$2y$")) {
            return bcryptMatches(rawPassword, stored);
        }
        if (stored.matches("(?i)[0-9a-f]{64}")) {
            return constantTimeEquals(sha256Hex(rawPassword), stored);
        }
        // Legacy plain-text hash (π.χ. χειροκίνητη εγγραφή στη βάση).
        return constantTimeEquals(rawPassword, stored);
    }

    // ------------------------------------------------------------------
    // Internals
    // ------------------------------------------------------------------

    private static boolean bcryptMatches(String rawPassword, String storedHash) {
        String[] candidates = {
                "org.mindrot.jbcrypt.BCrypt",
                "org.springframework.security.crypto.bcrypt.BCrypt"
        };
        for (String className : candidates) {
            try {
                Class<?> type = Class.forName(className);
                Method checkpw = type.getMethod("checkpw", String.class, String.class);
                Object result = checkpw.invoke(null, rawPassword, storedHash);
                return Boolean.TRUE.equals(result);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // δοκιμάζουμε τον επόμενο υποψήφιο
            }
        }
        return false;
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("Ο αλγόριθμος SHA-256 δεν είναι διαθέσιμος.", error);
        }
    }

    private static boolean constantTimeEquals(String left, String right) {
        return MessageDigest.isEqual(
                left.getBytes(StandardCharsets.UTF_8),
                right.getBytes(StandardCharsets.UTF_8));
    }
}
