package com.example.compview.util;

import com.example.compview.model.ActionType;
import com.example.compview.model.AppUser;
import com.example.compview.model.ReportRequest;
import com.example.compview.model.RequestStatus;
import com.example.compview.model.RoomInventory;
import com.example.compview.model.UserRole;

import java.util.List;

/**
 * Ετικέτες (ελληνικά) και CSS style classes για τα enums και τις καταστάσεις του UI.
 *
 * <p>Οι πίνακες ετικετών είναι παράλληλοι με το {@code values()} κάθε enum. Ο static
 * έλεγχος στο τέλος αποτυγχάνει νωρίς αν προστεθεί νέα τιμή και ξεχαστεί η ετικέτα.</p>
 */
public final class Labels {

    public static final String EMPTY = "—";

    private static final String[] ACTION_LABELS = {
            "Μεταφορά μεταξύ αιθουσών",
            "Έλλειψη πανεπιστημίου",
            "Παραλαβή",
            "Καταστροφή",
            "Δέσμευση"
    };

    private static final String[] STATUS_LABELS = {
            "Εκκρεμεί",
            "Εγκρίθηκε",
            "Απορρίφθηκε"
    };

    private static final String[] ROLE_LABELS = {
            "Καθηγητής",
            "Υπεύθυνος Εργαστηρίου",
            "Διαχειριστής"
    };

    static {
        if (ACTION_LABELS.length != ActionType.values().length
                || STATUS_LABELS.length != RequestStatus.values().length
                || ROLE_LABELS.length != UserRole.values().length) {
            throw new IllegalStateException(
                    "Οι ετικέτες του Labels δεν αντιστοιχούν 1:1 με τα enums.");
        }
    }

    private Labels() {
    }

    // ------------------------------------------------------------------
    // ActionType
    // ------------------------------------------------------------------

    public static List<String> actionTypes() {
        return List.of(ACTION_LABELS);
    }

    public static String action(ActionType type) {
        return type == null ? EMPTY : ACTION_LABELS[type.ordinal()];
    }

    public static ActionType actionOf(String label) {
        int index = indexOf(ACTION_LABELS, label);
        return index < 0 ? null : ActionType.values()[index];
    }

    // ------------------------------------------------------------------
    // RequestStatus
    // ------------------------------------------------------------------

    public static List<String> statuses() {
        return List.of(STATUS_LABELS);
    }

    public static String status(RequestStatus status) {
        return status == null ? EMPTY : STATUS_LABELS[status.ordinal()];
    }

    public static RequestStatus statusOf(String label) {
        int index = indexOf(STATUS_LABELS, label);
        return index < 0 ? null : RequestStatus.values()[index];
    }

    public static String statusBadgeStyle(RequestStatus status) {
        if (status == null) {
            return "badge-neutral";
        }
        return switch (status) {
            case PENDING -> "badge-warning";
            case APPROVED -> "badge-success";
            case REJECTED -> "badge-danger";
        };
    }

    // ------------------------------------------------------------------
    // UserRole
    // ------------------------------------------------------------------

    public static List<String> roles() {
        return List.of(ROLE_LABELS);
    }

    public static String role(UserRole role) {
        return role == null ? EMPTY : ROLE_LABELS[role.ordinal()];
    }

    public static UserRole roleOf(String label) {
        int index = indexOf(ROLE_LABELS, label);
        return index < 0 ? null : UserRole.values()[index];
    }

    // ------------------------------------------------------------------
    // Καταστάσεις αποθέματος
    // ------------------------------------------------------------------

    public static String inventoryState(RoomInventory inventory) {
        if (inventory == null || inventory.getTotalQuantity() == null) {
            return EMPTY;
        }
        int quantity = inventory.getTotalQuantity();
        if (quantity <= 0) {
            return "Εξαντλήθηκε";
        }
        return inventory.isBelowThreshold() ? "Χαμηλό" : "Επαρκές";
    }

    public static String inventoryBadgeStyle(RoomInventory inventory) {
        if (inventory == null || inventory.getTotalQuantity() == null) {
            return "badge-neutral";
        }
        if (inventory.getTotalQuantity() <= 0) {
            return "badge-danger";
        }
        return inventory.isBelowThreshold() ? "badge-warning" : "badge-success";
    }

    // ------------------------------------------------------------------
    // Διάφορα
    // ------------------------------------------------------------------

    /** Διαδρομή αίτησης, π.χ. {@code E-201 → E-202}. */
    public static String route(ReportRequest request) {
        if (request == null) {
            return EMPTY;
        }
        String source = request.getSourceRoom() == null ? EMPTY : request.getSourceRoom().getRoomCode();
        String target = request.getTargetRoom() == null ? EMPTY : request.getTargetRoom().getRoomCode();
        return source + " → " + target;
    }

    public static String personName(AppUser user) {
        if (user == null) {
            return EMPTY;
        }
        String first = user.getFirstName() == null ? "" : user.getFirstName().strip();
        String last = user.getLastName() == null ? "" : user.getLastName().strip();
        String full = (first + " " + last).strip();
        if (!full.isEmpty()) {
            return full;
        }
        return user.getUsername() == null ? EMPTY : user.getUsername();
    }

    /** Εξάγει το package από την περιγραφή, π.χ. {@code (DIP-8)} → {@code DIP-8}. */
    public static String extractPackage(String description) {
        if (description == null) {
            return EMPTY;
        }
        int end = description.lastIndexOf(')');
        if (end < 0) {
            return EMPTY;
        }
        int start = description.lastIndexOf('(', end);
        if (start < 0 || start + 1 >= end) {
            return EMPTY;
        }
        String token = description.substring(start + 1, end).strip();
        return token.isEmpty() ? EMPTY : token;
    }

    /** Σημείωση απόρριψης που έχει γραφτεί στο {@code content} με πρόθεμα {@code [Απόρριψη]}. */
    public static String rejectionNote(String content) {
        if (content == null) {
            return EMPTY;
        }
        int index = content.indexOf("[Απόρριψη]");
        if (index < 0) {
            return EMPTY;
        }
        return content.substring(index + "[Απόρριψη]".length()).strip();
    }

    private static int indexOf(String[] labels, String value) {
        if (value == null) {
            return -1;
        }
        for (int i = 0; i < labels.length; i++) {
            if (labels[i].equals(value)) {
                return i;
            }
        }
        return -1;
    }
}
