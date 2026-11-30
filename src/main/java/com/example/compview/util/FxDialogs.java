package com.example.compview.util;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextInputDialog;
import javafx.stage.Window;

import java.util.Optional;
import java.util.OptionalInt;

/**
 * Έτοιμοι διάλογοι για τα views. Όλοι δέχονται ως «μήνυμα» ή έτοιμο κείμενο ή
 * {@link Throwable}, το οποίο μεταφράζεται μέσω του {@link ErrorTranslator} —
 * έτσι κανένα controller δεν εμφανίζει raw SQL/PSQLException.
 */
public final class FxDialogs {

    private FxDialogs() {
    }

    public static void error(String header, Throwable error) {
        error(header, ErrorTranslator.toUserMessage(error));
    }

    public static void error(String header, String message) {
        // Το alert εμφανίζεται μετά το τρέχον event/layout, ώστε να μη δημιουργείται
        // nested event loop μέσα στο initialize() ενός FXML view.
        javafx.application.Platform.runLater(
                () -> alert(Alert.AlertType.ERROR, header, message).showAndWait());
    }

    public static void info(String header, String message) {
        javafx.application.Platform.runLater(
                () -> alert(Alert.AlertType.INFORMATION, header, message).showAndWait());
    }

    public static void warn(String header, String message) {
        javafx.application.Platform.runLater(
                () -> alert(Alert.AlertType.WARNING, header, message).showAndWait());
    }

    public static boolean confirm(String header, String message) {
        Optional<ButtonType> result = alert(Alert.AlertType.CONFIRMATION, header, message).showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }

    public static Optional<String> prompt(String header, String label, String initialValue) {
        TextInputDialog dialog = new TextInputDialog(initialValue == null ? "" : initialValue);
        dialog.setTitle("CompView");
        dialog.setHeaderText(header);
        dialog.setContentText(label);
        Window owner = owner();
        if (owner != null) {
            dialog.initOwner(owner);
        }
        return dialog.showAndWait();
    }

    /** Ζητά θετικό ακέραιο· επαναλαμβάνει μέχρι να δοθεί έγκυρη τιμή ή ακύρωση. */
    public static OptionalInt promptPositiveInt(String header, String label, int initialValue) {
        while (true) {
            TextInputDialog dialog = new TextInputDialog(String.valueOf(initialValue));
            dialog.setTitle("CompView");
            dialog.setHeaderText(header);
            dialog.setContentText(label);
            Window owner = owner();
            if (owner != null) {
                dialog.initOwner(owner);
            }
            Optional<String> result = dialog.showAndWait();
            if (result.isEmpty()) {
                return OptionalInt.empty();
            }
            try {
                int value = Integer.parseInt(result.get().strip());
                if (value > 0) {
                    return OptionalInt.of(value);
                }
            } catch (NumberFormatException ignored) {
                // πέφτει στο μήνυμα παρακάτω
            }
            error("Μη έγκυρη τιμή", "Δώστε θετικό ακέραιο αριθμό.");
        }
    }

    // ------------------------------------------------------------------

    private static Alert alert(Alert.AlertType type, String header, String message) {
        Alert alert = new Alert(type);
        alert.setTitle("CompView");
        alert.setHeaderText(header);
        alert.setContentText(message);
        Window owner = owner();
        if (owner != null) {
            alert.initOwner(owner);
        }
        alert.getDialogPane().setMinWidth(460);
        return alert;
    }

    private static Window owner() {
        for (Window window : Window.getWindows()) {
            if (window.isFocused()) {
                return window;
            }
        }
        for (Window window : Window.getWindows()) {
            if (window.isShowing()) {
                return window;
            }
        }
        return null;
    }
}
