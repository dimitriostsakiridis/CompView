package com.example.compview.ui;

import com.example.compview.model.Component;
import com.example.compview.model.Room;
import com.example.compview.model.RoomInventory;
import com.example.compview.util.FxDialogs;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.stage.Window;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Φόρμα δημιουργίας/επεξεργασίας γραμμής {@code room_inventory}
 * (ποσότητα + όριο ειδοποίησης), κατασκευασμένη σε Java ώστε το
 * {@code RoomInventory.fxml} να μείνει αναλλοίωτο.
 *
 * <p>Ο διάλογος δεν γράφει στη βάση. Επιστρέφει {@link InventoryForm} και ο
 * controller καλεί {@code InventoryService#create} ή {@code #update}.</p>
 */
public final class InventoryEditorDialog {

    /** Τα πεδία της φόρμας. */
    public record InventoryForm(int roomId, int componentId, int totalQuantity, int minThreshold) {
    }

    private InventoryEditorDialog() {
    }

    /**
     * @param existing {@code null} για νέα καταχώριση. Σε επεξεργασία η αίθουσα και το
     *                 εξάρτημα είναι κλειδωμένα (αποτελούν το composite PK)
     */
    public static Optional<InventoryForm> show(Window owner, List<Room> rooms,
                                               List<Component> components,
                                               RoomInventory existing) {
        if (rooms.isEmpty() || components.isEmpty()) {
            FxDialogs.warn("Απόθεμα", "Δεν βρέθηκαν αίθουσες ή εξαρτήματα.");
            return Optional.empty();
        }
        boolean edit = existing != null;

        Dialog<InventoryForm> dialog = new Dialog<>();
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setTitle(edit ? "Επεξεργασία αποθέματος" : "Νέα καταχώριση αποθέματος");
        dialog.setHeaderText(edit
                ? "Αίθουσα " + existing.getRoom().getRoomCode()
                + " · " + existing.getComponent().getComponentCode()
                : "Νέα γραμμή αποθέματος");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        ComboBox<String> cmbRoom = new ComboBox<>();
        List<String> roomLabels = new ArrayList<>();
        for (Room room : rooms) {
            roomLabels.add(room.getRoomCode() + " — " + (room.getName() == null ? "" : room.getName()));
        }
        cmbRoom.getItems().addAll(roomLabels);
        cmbRoom.getSelectionModel().select(Math.max(0, indexOfRoom(rooms, edit ? existing.getRoom().getRoomId() : null)));
        cmbRoom.setDisable(edit);
        cmbRoom.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> cmbComponent = new ComboBox<>();
        List<String> componentLabels = new ArrayList<>();
        for (Component component : components) {
            componentLabels.add(component.getComponentCode() + " — " + component.getName());
        }
        cmbComponent.getItems().addAll(componentLabels);
        cmbComponent.getSelectionModel().select(Math.max(0,
                indexOfComponent(components, edit ? existing.getComponent().getComponentId() : null)));
        cmbComponent.setDisable(edit);
        cmbComponent.setMaxWidth(Double.MAX_VALUE);

        TextField txtQuantity = new TextField(String.valueOf(edit ? safe(existing.getTotalQuantity()) : 0));
        TextField txtThreshold = new TextField(String.valueOf(edit ? safe(existing.getMinThreshold()) : 0));

        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(10);
        form.setPadding(new Insets(16));
        form.add(new Label("Αίθουσα"), 0, 0);
        form.add(cmbRoom, 1, 0);
        form.add(new Label("Εξάρτημα"), 0, 1);
        form.add(cmbComponent, 1, 1);
        form.add(new Label("Ποσότητα"), 0, 2);
        form.add(txtQuantity, 1, 2);
        form.add(new Label("Όριο ειδοποίησης"), 0, 3);
        form.add(txtThreshold, 1, 3);
        GridPane.setHgrow(cmbRoom, Priority.ALWAYS);
        GridPane.setHgrow(cmbComponent, Priority.ALWAYS);
        GridPane.setHgrow(txtQuantity, Priority.ALWAYS);
        GridPane.setHgrow(txtThreshold, Priority.ALWAYS);

        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().setPrefWidth(520);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            if (parse(txtQuantity.getText()) == null || parse(txtThreshold.getText()) == null) {
                event.consume();
                FxDialogs.warn("Απόθεμα", "Η ποσότητα και το όριο πρέπει να είναι μη αρνητικοί ακέραιοι.");
                return;
            }
            if (cmbRoom.getSelectionModel().getSelectedIndex() < 0
                    || cmbComponent.getSelectionModel().getSelectedIndex() < 0) {
                event.consume();
                FxDialogs.warn("Απόθεμα", "Επιλέξτε αίθουσα και εξάρτημα.");
            }
        });

        dialog.setResultConverter(button -> {
            if (button != ButtonType.OK) {
                return null;
            }
            Integer quantity = parse(txtQuantity.getText());
            Integer threshold = parse(txtThreshold.getText());
            int roomIndex = cmbRoom.getSelectionModel().getSelectedIndex();
            int componentIndex = cmbComponent.getSelectionModel().getSelectedIndex();
            if (quantity == null || threshold == null || roomIndex < 0 || componentIndex < 0) {
                return null;
            }
            return new InventoryForm(
                    rooms.get(roomIndex).getRoomId(),
                    components.get(componentIndex).getComponentId(),
                    quantity,
                    threshold);
        });

        return dialog.showAndWait();
    }

    // ------------------------------------------------------------------

    private static Integer parse(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            int value = Integer.parseInt(text.strip());
            return value < 0 ? null : value;
        } catch (NumberFormatException error) {
            return null;
        }
    }

    private static int safe(Integer value) {
        return value == null ? 0 : value;
    }

    private static int indexOfRoom(List<Room> rooms, Integer roomId) {
        if (roomId != null) {
            for (int i = 0; i < rooms.size(); i++) {
                if (roomId.equals(rooms.get(i).getRoomId())) {
                    return i;
                }
            }
        }
        return 0;
    }

    private static int indexOfComponent(List<Component> components, Integer componentId) {
        if (componentId != null) {
            for (int i = 0; i < components.size(); i++) {
                if (componentId.equals(components.get(i).getComponentId())) {
                    return i;
                }
            }
        }
        return 0;
    }
}
