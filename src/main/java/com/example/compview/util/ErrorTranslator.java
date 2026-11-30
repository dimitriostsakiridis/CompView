package com.example.compview.util;

import org.hibernate.JDBCException;

import java.sql.SQLException;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Μεταφράζει οποιοδήποτε σφάλμα πρόσβασης δεδομένων σε φιλικό μήνυμα χρήστη.
 *
 * <p>Οι τεχνικές λεπτομέρειες (SQL, ονόματα πινάλων/στηλών, stack trace) γράφονται
 * <b>μόνο</b> στο log της εφαρμογής. Στο UI φτάνει αποκλειστικά το μήνυμα που
 * επιστρέφει η {@link #toUserMessage(Throwable)}.</p>
 */
public final class ErrorTranslator {

    private static final Logger LOG = Logger.getLogger("com.example.compview.db");

    private ErrorTranslator() {
    }

    /** Επιστρέφει {@link AppException} (ή την ίδια, αν είναι ήδη τέτοια) και καταγράφει το σφάλμα. */
    public static AppException translate(Throwable error) {
        if (error instanceof AppException appException) {
            return appException;
        }
        LOG.log(Level.SEVERE, "Σφάλμα βάσης δεδομένων", error);
        return new AppException(toUserMessage(error), error);
    }

    /** Φιλικό, στατικό μήνυμα για τον χρήστη — χωρίς SQL λεπτομέρειες. */
    public static String toUserMessage(Throwable error) {
        if (error == null) {
            return "Παρουσιάστηκε άγνωστο σφάλμα.";
        }
        if (error instanceof AppException appException) {
            return appException.getMessage();
        }

        String sqlState = sqlState(error);
        if (sqlState != null) {
            String message = forSqlState(sqlState);
            if (message != null) {
                return message;
            }
        }

        String serverMessage = serverMessage(error);
        if (serverMessage != null) {
            String business = forBusinessMessage(serverMessage);
            if (business != null) {
                return business;
            }
        }

        if (isConnectionFailure(error)) {
            return "Δεν ήταν δυνατή η σύνδεση με τη βάση δεδομένων. "
                    + "Ελέγξτε τη σύνδεση δικτύου και τις ρυθμίσεις του hibernate.cfg.xml.";
        }
        if (error instanceof org.hibernate.HibernateException && sqlState == null) {
            return "Παρουσιάστηκε σφάλμα κατά την επικοινωνία με τη βάση δεδομένων. "
                    + "Δοκιμάστε ξανά ή επικοινωνήστε με τον διαχειριστή.";
        }
        return "Η ενέργεια δεν ολοκληρώθηκε. Δοκιμάστε ξανά ή επικοινωνήστε με τον διαχειριστή.";
    }

    // ------------------------------------------------------------------
    // SQLState mapping
    // ------------------------------------------------------------------

    private static String forSqlState(String state) {
        switch (state) {
            case "23505": // unique_violation
                return "Υπάρχει ήδη εγγραφή με τα ίδια μοναδικά στοιχεία (π.χ. κωδικός ή όνομα χρήστη).";
            case "23503": // foreign_key_violation
                return "Η εγγραφή αναφέρεται σε στοιχείο που δεν υπάρχει (έλεγχος συσχέτισης).";
            case "23502": // not_null_violation
                return "Λείπει υποχρεωτικό πεδίο. Συμπληρώστε όλα τα απαιτούμενα στοιχεία.";
            case "23514": // check_violation
                return "Τα δεδομένα δεν πληρούν τους κανόνες ελέγχου της βάσης.";
            case "22001": // string_data_right_truncation
                return "Κάποιο κείμενο υπερβαίνει το επιτρεπτό μήκος.";
            case "22003": // numeric_value_out_of_range
                return "Κάποιος αριθμός είναι εκτός επιτρεπτού εύρους.";
            case "40001": // serialization_failure
                return "Σύγκρουση ταυτόχρονων συναλλαγών: μια άλλη συναλλαγή άλλαξε το ίδιο απόθεμα. "
                        + "Η αλλαγή ακυρώθηκε (rollback) — δοκιμάστε ξανά.";
            case "40P01": // deadlock_detected
                return "Ανιχνεύθηκε αδιέξοδο (deadlock) και η συναλλαγή ακυρώθηκε. Δοκιμάστε ξανά.";
            case "55P03": // lock_not_available
                return "Το απόθεμα είναι κλειδωμένο από άλλη συναλλαγή αυτή τη στιγμή. Δοκιμάστε ξανά σε λίγο.";
            case "57014": // query_canceled
                return "Το αίτημα ακυρώθηκε λόγω υπέρβασης χρόνου.";
            case "42501": // insufficient_privilege
                return "Δεν υπάρχει δικαίωμα εκτέλεσης αυτής της ενέργειας στη βάση δεδομένων.";
            case "42P01": // undefined_table
            case "42703": // undefined_column
                return "Το σχήμα της βάσης δεδομένων δεν ταιριάζει με τις οντότητες της εφαρμογής. "
                        + "Εκτελέστε ξανά το schema.sql.";
            case "3D000": // invalid_catalog_name
                return "Η βάση δεδομένων δεν βρέθηκε. Ελέγξτε το hibernate.connection.url.";
            case "28P01": // invalid_password
            case "28000": // invalid_authorization_specification
                return "Αποτυχία ταυτοποίησης στη βάση δεδομένων (λάθος στοιχεία σύνδεσης).";
            case "08001":
            case "08003":
            case "08004":
            case "08006":
            case "08007":
                return "Δεν ήταν δυνατή η σύνδεση με τη βάση δεδομένων. "
                        + "Ελέγξτε το δίκτυο και τις ρυθμίσεις του hibernate.cfg.xml.";
            case "P0001": // raise_exception (business rule)
            case "P0002": // no_data_found
                return null; // χειρίζεται το forBusinessMessage()
            default:
                return null;
        }
    }

    // ------------------------------------------------------------------
    // Business messages raised by the PL/pgSQL procedures
    // ------------------------------------------------------------------

    private static String forBusinessMessage(String serverMessage) {
        String message = serverMessage.toLowerCase(Locale.ROOT);
        if (message.contains("insufficient stock")) {
            return "Ανεπαρκές απόθεμα για την έγκριση του αιτήματος. "
                    + "Ελέγξτε τις ποσότητες και το απόθεμα της αίθουσας προέλευσης.";
        }
        if (message.contains("cannot be approved")) {
            return "Το αίτημα δεν είναι σε κατάσταση PENDING και δεν μπορεί να εγκριθεί.";
        }
        if (message.contains("was not found")) {
            return "Το αίτημα δεν βρέθηκε (ίσως διαγράφηκε). Ανανεώστε τη λίστα.";
        }
        if (message.contains("no room_inventory row")) {
            return "Δεν υπάρχει καταχώριση αποθέματος για το εξάρτημα στην αίθουσα προέλευσης.";
        }
        if (message.contains("source and target room are the same")) {
            return "Η αίθουσα προέλευσης και η αίθουσα προορισμού πρέπει να είναι διαφορετικές.";
        }
        if (message.contains("requires a target room")) {
            return "Ο τύπος ενέργειας απαιτεί αίθουσα προορισμού.";
        }
        if (message.contains("requires a source room")) {
            return "Ο τύπος ενέργειας απαιτεί αίθουσα προέλευσης.";
        }
        if (message.contains("invalid quantity")) {
            return "Το αίτημα περιέχει μη έγκυρη ποσότητα.";
        }
        if (message.contains("unsupported action_type")) {
            return "Ο τύπος ενέργειας του αιτήματος δεν υποστηρίζεται.";
        }
        if (message.contains("does not exist")) {
            return "Ο χρήστης που εκτελεί την ενέργεια δεν βρέθηκε.";
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static String sqlState(Throwable error) {
        Throwable current = error;
        int depth = 0;
        while (current != null && depth++ < 12) {
            if (current instanceof JDBCException jdbcException) {
                String state = jdbcException.getSQLState();
                if (state != null && !state.isBlank()) {
                    return state;
                }
            }
            if (current instanceof SQLException sqlException) {
                String state = sqlException.getSQLState();
                if (state != null && !state.isBlank()) {
                    return state;
                }
            }
            current = current.getCause();
        }
        return null;
    }

    private static String serverMessage(Throwable error) {
        Throwable current = error;
        int depth = 0;
        while (current != null && depth++ < 12) {
            if (current instanceof JDBCException) {
                Throwable cause = current.getCause();
                if (cause instanceof SQLException sqlException && sqlException.getMessage() != null) {
                    return sqlException.getMessage();
                }
            }
            if (current instanceof SQLException sqlException && sqlException.getMessage() != null) {
                return sqlException.getMessage();
            }
            current = current.getCause();
        }
        return null;
    }

    private static boolean isConnectionFailure(Throwable error) {
        Throwable current = error;
        int depth = 0;
        while (current != null && depth++ < 12) {
            if (current instanceof java.net.ConnectException
                    || current instanceof java.net.UnknownHostException
                    || current instanceof java.net.SocketTimeoutException) {
                return true;
            }
            String message = current.getMessage();
            if (message != null) {
                String lower = message.toLowerCase(Locale.ROOT);
                if (lower.contains("connection refused") || lower.contains("unable to open jdbc connection")
                        || lower.contains("communications link failure") || lower.contains("the connection attempt failed")) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }
}
