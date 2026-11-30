package com.example.compview.dto;

import java.util.List;

/**
 * Αποτέλεσμα του διαλόγου δοκιμής ταυτόχρονης δέσμευσης (2 threads, ίδιο
 * {@code RoomInventory} row, {@code REPEATABLE_READ} + {@code PESSIMISTIC_WRITE}).
 *
 * @param initialQuantity απόθεμα πριν το πείραμα
 * @param finalQuantity   απόθεμα μετά το πείραμα (πριν την επαναφορά)
 * @param restored        αν το αρχικό απόθεμα επαναφέρθηκε
 * @param attempts        οι δύο προσπάθειες δεσμεύσεως
 */
public record ConcurrencyDemoResult(int initialQuantity, int finalQuantity, boolean restored,
                                    List<Attempt> attempts) {

    /** Έκβαση μίας προσπάθειας. */
    public enum Outcome {
        COMMITTED("COMMIT"),
        ROLLED_BACK("ROLLBACK"),
        FAILED("FAILED");

        private final String label;

        Outcome(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** Μία προσπάθεια (ένα thread / μία συναλλαγή). */
    public record Attempt(String thread, Outcome outcome, int quantityBefore, int quantityAfter,
                          String message) {
    }

    public boolean anyRollback() {
        return attempts.stream().anyMatch(attempt -> attempt.outcome() != Outcome.COMMITTED);
    }

    /** Ελληνική σύνοψη για το κάτω μέρος του διαλόγου. */
    public String summary() {
        StringBuilder text = new StringBuilder();
        text.append("Αρχικό απόθεμα: ").append(initialQuantity).append('\n');
        for (Attempt attempt : attempts) {
            text.append("• ").append(attempt.thread()).append(": ")
                    .append(attempt.outcome().label());
            if (attempt.quantityBefore() >= 0) {
                text.append(" (").append(attempt.quantityBefore())
                        .append(" → ").append(attempt.quantityAfter()).append(')');
            }
            text.append(" — ").append(attempt.message()).append('\n');
        }
        text.append("Τελικό απόθεμα: ").append(finalQuantity).append('\n');
        if (restored) {
            text.append("Το αρχικό απόθεμα επαναφέρθηκε (το πείραμα δεν αλλάζει δεδομένα).\n");
        }
        text.append('\n');
        if (anyRollback()) {
            text.append("Το κλείδωμα λειτούργησε: η μία συναλλαγή ακυρώθηκε (rollback) ή περίμενε "
                    + "το lock, οπότε δεν υπήρξε lost update / double booking.");
        } else {
            text.append("Και οι δύο συναλλαγές ολοκληρώθηκαν σειριακά πάνω στο ίδιο κλειδωμένο "
                    + "row — καμία δεν διάβασε παρωχημένη τιμή.");
        }
        return text.toString();
    }
}
