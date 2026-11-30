package com.example.compview.util;

/**
 * Εξαίρεση της εφαρμογής που μεταφέρει μήνυμα <b>έτοιμο για προβολή</b> στον χρήστη.
 *
 * <p>Κάθε σφάλμα βάσης δεδομένων μεταφράζεται από τον {@link ErrorTranslator} σε μία
 * τέτοια εξαίρεση, ώστε τα controllers να δείχνουν φιλικό κείμενο και να μην εκθέτουν
 * ποτέ raw SQL / {@code PSQLException} λεπτομέρειες.</p>
 */
public class AppException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AppException(String message) {
        super(message);
    }

    public AppException(String message, Throwable cause) {
        super(message, cause);
    }
}
