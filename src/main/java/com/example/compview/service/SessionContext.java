package com.example.compview.service;

import com.example.compview.model.AppUser;
import com.example.compview.model.Room;
import com.example.compview.model.UserRole;
import com.example.compview.util.AppException;
import com.example.compview.util.Labels;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;

/**
 * Ο ενεργός χρήστης της εφαρμογής (session context).
 *
 * <p>Κρατά τον {@link AppUser} που συνδέθηκε μέσω {@link AuthService} και — για τους
 * {@code LAB_MANAGER} — την αίθουσα για την οποία είναι υπεύθυνος. Όλα τα views
 * διαβάζουν από εδώ, ώστε να μην ξαναρωτούν τη βάση σε κάθε οθόνη.</p>
 */
public final class SessionContext {

    private static final ReadOnlyObjectWrapper<AppUser> USER = new ReadOnlyObjectWrapper<>();
    private static final ReadOnlyObjectWrapper<Room> RESPONSIBLE_ROOM = new ReadOnlyObjectWrapper<>();

    private SessionContext() {
    }

    static void signIn(AppUser user, Room responsibleRoom) {
        USER.set(user);
        RESPONSIBLE_ROOM.set(responsibleRoom);
    }

    public static void signOut() {
        USER.set(null);
        RESPONSIBLE_ROOM.set(null);
    }

    public static AppUser getUser() {
        return USER.get();
    }

    public static ReadOnlyObjectProperty<AppUser> userProperty() {
        return USER.getReadOnlyProperty();
    }

    public static boolean isSignedIn() {
        return USER.get() != null;
    }

    public static Integer getUserId() {
        AppUser user = USER.get();
        return user == null ? null : user.getUserId();
    }

    public static UserRole getRole() {
        AppUser user = USER.get();
        return user == null ? null : user.getRole();
    }

    public static boolean hasRole(UserRole role) {
        return getRole() == role;
    }

    public static boolean isAdmin() {
        return hasRole(UserRole.ADMIN);
    }

    public static boolean isLabManager() {
        return hasRole(UserRole.LAB_MANAGER);
    }

    public static boolean isProfessor() {
        return hasRole(UserRole.PROFESSOR);
    }

    /**
     * Ελέγχει αν ο συνδεδεμένος χρήστης έχει έναν από τους επιτρεπόμενους ρόλους.
     * Το καλούμε από το service layer πριν αγγίξουμε τη βάση, γιατί ο έλεγχος
     * μόνο στο UI δεν αρκεί. Αν δεν επιτρέπεται, πετάει AppException με φιλικό μήνυμα.
     *
     * @param action π.χ. «εγκρίνετε αιτήματα»
     * @param allowedRoles οι ρόλοι που επιτρέπονται
     */
    public static void requireAnyRole(String action, UserRole... allowedRoles) {
        UserRole role = getRole();
        if (role == null) {
            throw new AppException("Δεν υπάρχει ενεργός χρήστης. Συνδεθείτε ξανά για να "
                    + action + ".");
        }
        for (UserRole allowed : allowedRoles) {
            if (role == allowed) {
                return;
            }
        }
        throw new AppException("Δεν έχετε δικαίωμα να " + action + ". Απαιτούμενος ρόλος: "
                + joinRoles(allowedRoles) + ".");
    }

    private static String joinRoles(UserRole... roles) {
        StringBuilder text = new StringBuilder();
        for (UserRole role : roles) {
            if (text.length() > 0) {
                text.append(" ή ");
            }
            text.append(Labels.role(role));
        }
        return text.toString();
    }

    /** Η αίθουσα του υπεύθυνου εργαστηρίου (ή {@code null} για άλλους ρόλους). */
    public static Room getResponsibleRoom() {
        return RESPONSIBLE_ROOM.get();
    }

    public static Integer getRoomId() {
        Room room = RESPONSIBLE_ROOM.get();
        return room == null ? null : room.getRoomId();
    }

    public static String getDisplayName() {
        AppUser user = USER.get();
        if (user == null) {
            return Labels.EMPTY;
        }
        String first = user.getFirstName() == null ? "" : user.getFirstName().strip();
        String last = user.getLastName() == null ? "" : user.getLastName().strip();
        String full = (first + " " + last).strip();
        return full.isEmpty() ? user.getUsername() : full;
    }

    public static String getRoleLabel() {
        return Labels.role(getRole());
    }

    public static String getRoomLabel() {
        Room room = RESPONSIBLE_ROOM.get();
        if (room == null) {
            return Labels.EMPTY;
        }
        String name = room.getName() == null ? "" : room.getName();
        return name.isBlank() ? room.getRoomCode() : room.getRoomCode() + " · " + name;
    }
}
