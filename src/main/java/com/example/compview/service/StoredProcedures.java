package com.example.compview.service;

import org.hibernate.Session;
import org.hibernate.query.NativeQuery;

/**
 * Κλήσεις των αποθηκευμένων διαδικασιών της PostgreSQL.
 *
 * <p><b>Γιατί native και όχι HQL;</b> Η HQL/JPQL δεν έχει σύνταξη κλήσης αποθηκευμένης
 * διαδικασίας. Οι δύο κλήσεις {@code CALL ...} είναι οι <i>μοναδικές</i> native εντολές
 * της εφαρμογής: δεν αναφέρονται σε πίνακες ή στήλες και εκτελούνται μέσα στην
 * ενεργή συναλλαγή του Hibernate, ώστε το rollback της διαδικασίας να είναι και
 * rollback της συναλλαγής. Όλα τα υπόλοιπα queries είναι HQL πάνω στα entities.</p>
 */
public final class StoredProcedures {

    /** Έγκριση αίτησης: ελέγχει/δεσμεύει απόθεμα και θέτει status = APPROVED. */
    public static final String APPROVE_REQUEST =
            "CALL process_request_approval(:reportId, :approverId)";

    /** Έλεγχος ελλείψεως και αυτόματη δημιουργία αιτήματος UNIVERSITY_SHORTAGE. */
    public static final String CHECK_AND_CREATE_SHORTAGE =
            "CALL check_and_create_shortage(:roomId, :componentId)";

    private StoredProcedures() {
    }

    public static void approveRequest(Session session, int reportId, int approverId) {
        call(session, APPROVE_REQUEST, "reportId", reportId, "approverId", approverId);
    }

    public static void checkAndCreateShortage(Session session, int roomId, int componentId) {
        call(session, CHECK_AND_CREATE_SHORTAGE, "roomId", roomId, "componentId", componentId);
    }

    private static void call(Session session, String statement,
                             String firstName, Object firstValue,
                             String secondName, Object secondValue) {
        // Τυχόν εκκρεμείς αλλαγές πρέπει να έχουν γραφτεί πριν την CALL.
        session.flush();
        NativeQuery<?> call = session.createNativeQuery(statement);
        call.setParameter(firstName, firstValue);
        call.setParameter(secondName, secondValue);
        call.executeUpdate();
    }
}
