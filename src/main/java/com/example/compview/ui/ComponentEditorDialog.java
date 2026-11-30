package com.example.compview.ui;

import com.example.compview.model.Component;
import com.example.compview.util.FxDialogs;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.stage.Window;

import java.util.Optional;

/**
 * Φόρμα δημιουργίας/επεξεργασίας εξαρτήματος, κατασκευασμένη σε Java ώστε το
 * {@code ComponentCatalog.fxml} να μείνει αναλλοίωτο.
 *
 * <p>Ο διάλογος <b>δεν</b> γράφει στη βάση: επιστρέφει ένα {@link ComponentForm} και
 * ο controller καλεί το {@code ComponentService}.</p>
 */
public final class ComponentEditorDialog {

    /** Τα πεδία που συμπλήρωσε ο χρήστης. */
    public record ComponentForm(String code, String name, String description, String type) {
    }

    private ComponentEditorDialog() {
    }

    public static Optional<ComponentForm> show(Window owner, Component existing) {
        Dialog<ComponentForm> dialog = new Dialog<>();
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setTitle(existing == null ? "Νέο εξάρτημα" : "Επεξεργασία εξαρτήματος");
        dialog.setHeaderText(existing == null
                ? "Καταχώρηση νέου εξαρτήματος στον κατάλογο"
                : "Επεξεργασία: " + existing.getComponentCode());
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField txtCode = new TextField(existing == null ? "" : safe(existing.getComponentCode()));
        TextField txtName = new TextField(existing == null ? "" : safe(existing.getName()));
        TextField txtType = new TextField(existing == null ? "" : safe(existing.getComponentType()));
        TextArea txtDescription = new TextArea(existing == null ? "" : safe(existing.getDescription()));
        txtDescription.setPrefRowCount(4);
        txtDescription.setWrapText(true);

        txtCode.setPromptText("π.χ. IC-200");
        txtName.setPromptText("π.χ. Τελεστικός ενισχυτής TL072");
        txtType.setPromptText("PASSIVE / IC / BOARD / DISCRETE / CONNECTOR");

        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(10);
        form.setPadding(new Insets(16));
        form.add(new Label("Κωδικός *"), 0, 0);
        form.add(txtCode, 1, 0);
        form.add(new Label("Όνομα *"), 0, 1);
        form.add(txtName, 1, 1);
        form.add(new Label("Κατηγορία"), 0, 2);
        form.add(txtType, 1, 2);
        form.add(new Label("Περιγραφή"), 0, 3);
        form.add(txtDescription, 1, 3);
        GridPane.setHgrow(txtCode, Priority.ALWAYS);
        GridPane.setHgrow(txtName, Priority.ALWAYS);
        GridPane.setHgrow(txtType, Priority.ALWAYS);
        GridPane.setHgrow(txtDescription, Priority.ALWAYS);

        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().setPrefWidth(520);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            if (txtCode.getText() == null || txtCode.getText().isBlank()
                    || txtName.getText() == null || txtName.getText().isBlank()) {
                event.consume();
                FxDialogs.warn("Εξάρτημα", "Ο κωδικός και το όνομα είναι υποχρεωτικά.");
            }
        });

        dialog.setResultConverter(button -> {
            if (button != ButtonType.OK) {
                return null;
            }
            return new ComponentForm(
                    txtCode.getText() == null ? "" : txtCode.getText().strip(),
                    txtName.getText() == null ? "" : txtName.getText().strip(),
                    txtDescription.getText() == null ? "" : txtDescription.getText().strip(),
                    txtType.getText() == null ? "" : txtType.getText().strip());
        });

        return dialog.showAndWait();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
