package com.example.compview.ui;

import com.example.compview.dto.ConcurrencyDemoResult;
import com.example.compview.model.Component;
import com.example.compview.model.Room;
import com.example.compview.service.ComponentService;
import com.example.compview.service.ConcurrencyDemoService;
import com.example.compview.service.RoomService;
import com.example.compview.util.FxDialogs;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.ArrayList;
import java.util.List;

/**
 * Διάλογος «Δοκιμή ταυτόχρονης δέσμευσης».
 *
 * <p>Κατασκευάζεται εξ ολοκλήρου σε Java (κανένα νέο FXML), ώστε να προστεθεί ο
 * μηχανισμός επίδειξης χωρίς να αγγίξουμε τα υπάρχοντα views. Εκτελεί δύο
 * ταυτόχρονες δεσμεύσεις στο ίδιο {@code room_inventory} row μέσω
 * {@link ConcurrencyDemoService} και εμφανίζει ζωντανά: αναμονή στο lock,
 * commit/rollback και το τελικό απόθεμα.</p>
 */
public final class ConcurrencyDemoDialog {

    private ConcurrencyDemoDialog() {
    }

    /**
     * @param initialRoomId      προεπιλεγμένη αίθουσα (μπορεί {@code null})
     * @param initialComponentId προεπιλεγμένο εξάρτημα (μπορεί {@code null})
     * @param onFinished         callback όταν κλείσει ο διάλογος (refresh του view)
     */
    public static void show(Window owner, Integer initialRoomId, Integer initialComponentId,
                            Runnable onFinished) {
        List<Room> rooms;
        List<Component> components;
        try {
            rooms = new RoomService().findAll();
            components = new ComponentService().findAllForLookup();
        } catch (RuntimeException error) {
            FxDialogs.error("Δοκιμή ταυτόχρονης δέσμευσης", error);
            return;
        }
        if (rooms.isEmpty() || components.isEmpty()) {
            FxDialogs.warn("Δοκιμή ταυτόχρονης δέσμευσης",
                    "Δεν βρέθηκαν αίθουσες ή εξαρτήματα στη βάση.");
            return;
        }

        Label lblTitle = new Label("Δοκιμή ταυτόχρονης δέσμευσης (2 threads)");
        lblTitle.getStyleClass().add("page-title");

        Label lblIntro = new Label(
                "Δύο συναλλαγές REPEATABLE READ δεσμεύουν ταυτόχρονα μονάδες από την ίδια γραμμή "
                        + "αποθέματος. Η δεύτερη μπλοκάρει στο PESSIMISTIC_WRITE lock και είτε "
                        + "περιμένει, είτε κάνει rollback (serialization failure) — δεν χάνεται update. "
                        + "Στο τέλος το αρχικό απόθεμα επαναφέρεται.");
        lblIntro.setWrapText(true);

        ComboBox<String> cmbRoom = new ComboBox<>();
        List<String> roomLabels = new ArrayList<>();
        for (Room room : rooms) {
            roomLabels.add(room.getRoomCode() + " — " + (room.getName() == null ? "" : room.getName()));
        }
        cmbRoom.getItems().addAll(roomLabels);
        cmbRoom.getSelectionModel().select(indexOfRoom(rooms, initialRoomId));

        ComboBox<String> cmbComponent = new ComboBox<>();
        List<String> componentLabels = new ArrayList<>();
        for (Component component : components) {
            componentLabels.add(component.getComponentCode() + " — " + component.getName());
        }
        cmbComponent.getItems().addAll(componentLabels);
        cmbComponent.getSelectionModel().select(indexOfComponent(components, initialComponentId));

        Spinner<Integer> spnUnits = new Spinner<>(1, 20, 1);
        Spinner<Integer> spnHold = new Spinner<>(200, 5000, 1500, 100);

        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(10);
        form.setPadding(new Insets(4, 0, 4, 0));
        form.add(new Label("Αίθουσα"), 0, 0);
        form.add(cmbRoom, 1, 0);
        form.add(new Label("Εξάρτημα"), 0, 1);
        form.add(cmbComponent, 1, 1);
        form.add(new Label("Μονάδες ανά thread"), 0, 2);
        form.add(spnUnits, 1, 2);
        form.add(new Label("Διάρκεια lock (ms)"), 0, 3);
        form.add(spnHold, 1, 3);
        GridPane.setHgrow(cmbRoom, Priority.ALWAYS);
        GridPane.setHgrow(cmbComponent, Priority.ALWAYS);
        cmbRoom.setMaxWidth(Double.MAX_VALUE);
        cmbComponent.setMaxWidth(Double.MAX_VALUE);

        TextArea txtLog = new TextArea();
        txtLog.setEditable(false);
        txtLog.setWrapText(true);
        txtLog.setPrefRowCount(12);
        VBox.setVgrow(txtLog, Priority.ALWAYS);

        Label lblSummary = new Label("Έτοιμο για εκτέλεση.");
        lblSummary.setWrapText(true);

        Button btnRun = new Button("Έναρξη δοκιμής");
        btnRun.getStyleClass().add("btn-primary");
        Button btnClose = new Button("Κλείσιμο");

        HBox buttons = new HBox(10, btnRun, spacer(), btnClose);
        buttons.setAlignment(Pos.CENTER_RIGHT);

        VBox root = new VBox(12, lblTitle, lblIntro, form, buttons, txtLog, lblSummary);
        root.setPadding(new Insets(18));

        Stage stage = new Stage();
        stage.initModality(Modality.APPLICATION_MODAL);
        if (owner != null) {
            stage.initOwner(owner);
        }
        stage.setTitle("CompView · Concurrency Demo");
        Scene scene = new Scene(root, 760, 640);
        var css = ConcurrencyDemoDialog.class.getResource("/css/styles.css");
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }
        stage.setScene(scene);

        btnRun.setOnAction(event -> {
            int roomIndex = cmbRoom.getSelectionModel().getSelectedIndex();
            int componentIndex = cmbComponent.getSelectionModel().getSelectedIndex();
            if (roomIndex < 0 || componentIndex < 0) {
                FxDialogs.warn("Δοκιμή ταυτόχρονης δέσμευσης", "Επιλέξτε αίθουσα και εξάρτημα.");
                return;
            }
            Room room = rooms.get(roomIndex);
            Component component = components.get(componentIndex);
            int units = spnUnits.getValue();
            long holdMillis = spnHold.getValue();

            txtLog.clear();
            lblSummary.setText("Εκτελείται… (δύο συναλλαγές, παρακολουθήστε το log)");
            setBusy(true, btnRun, cmbRoom, cmbComponent, spnUnits, spnHold);

            Thread worker = new Thread(() -> {
                try {
                    ConcurrencyDemoResult result = new ConcurrencyDemoService().run(
                            room.getRoomId(), component.getComponentId(), units, holdMillis,
                            line -> appendLog(txtLog, line));
                    Platform.runLater(() -> {
                        lblSummary.setText(result.summary());
                        setBusy(false, btnRun, cmbRoom, cmbComponent, spnUnits, spnHold);
                    });
                } catch (RuntimeException error) {
                    Platform.runLater(() -> {
                        lblSummary.setText("Η δοκιμή απέτυχε.");
                        setBusy(false, btnRun, cmbRoom, cmbComponent, spnUnits, spnHold);
                        FxDialogs.error("Δοκιμή ταυτόχρονης δέσμευσης", error);
                    });
                }
            }, "compview-concurrency-demo");
            worker.setDaemon(true);
            worker.start();
        });

        btnClose.setOnAction(event -> stage.close());

        stage.showAndWait();
        if (onFinished != null) {
            onFinished.run();
        }
    }

    // ------------------------------------------------------------------

    private static void appendLog(TextArea area, String line) {
        Platform.runLater(() -> {
            area.appendText(line + System.lineSeparator());
            area.setScrollTop(Double.MAX_VALUE);
        });
    }

    private static void setBusy(boolean busy, Button btnRun, ComboBox<String> cmbRoom,
                                ComboBox<String> cmbComponent, Spinner<Integer> spnUnits,
                                Spinner<Integer> spnHold) {
        btnRun.setDisable(busy);
        cmbRoom.setDisable(busy);
        cmbComponent.setDisable(busy);
        spnUnits.setDisable(busy);
        spnHold.setDisable(busy);
    }

    private static Region spacer() {
        Region region = new Region();
        HBox.setHgrow(region, Priority.ALWAYS);
        return region;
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
