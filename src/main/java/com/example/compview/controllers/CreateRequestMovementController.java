package com.example.compview.controllers;

import com.example.compview.dto.CreateRequestCommand;
import com.example.compview.model.ActionType;
import com.example.compview.model.AppUser;
import com.example.compview.model.Component;
import com.example.compview.model.RequestItem;
import com.example.compview.model.Room;
import com.example.compview.service.AuthService;
import com.example.compview.service.ComponentService;
import com.example.compview.service.RequestService;
import com.example.compview.service.RoomService;
import com.example.compview.service.SessionContext;
import com.example.compview.util.FxDialogs;
import com.example.compview.util.Formatters;
import com.example.compview.util.Labels;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;

/**
 * Controller του {@code CreateRequestMovement.fxml} (modal dialog).
 *
 * <p>Σύνθετη αίτηση Master-Detail: ο χρήστης επιλέγει τύπο ενέργειας, αίθουσες,
 * παραλήπτη και προσθέτει γραμμές (εξάρτημα + ποσότητα). Με το Submit καλείται
 * {@code RequestService.create}, που γράφει {@code ReportRequest} + {@code RequestItem}
 * στην ίδια συναλλαγή.</p>
 */
public class CreateRequestMovementController {

    @FXML private VBox pnlCreateRequest;
    @FXML private HBox pnlModalHeader;
    @FXML private HBox pnlModalFooter;
    @FXML private HBox pnlLineItemInput;
    @FXML private Label lblModalTitle;
    @FXML private Label lblModalSubtitle;
    @FXML private Button btnCloseModal;
    @FXML private VBox pnlModalBody;
    @FXML private GridPane grdRequestForm;
    @FXML private ComboBox<String> cmbActionType;
    @FXML private ComboBox<String> cmbSourceRoom;
    @FXML private ComboBox<String> cmbTargetRoom;
    @FXML private ComboBox<String> cmbSelectComponent;
    @FXML private TextField txtRecipient;
    @FXML private TextField txtItemQuantity;
    @FXML private TextArea txtNotes;
    @FXML private VBox pnlLineItemsBox;
    @FXML private Label lblItemsAdded;
    @FXML private Label lblTotalUnits;
    @FXML private Button btnAddLineItem;
    @FXML private TableView<RequestItem> tblModalLineItems;
    @FXML private TableColumn<RequestItem, String> colModalCode;
    @FXML private TableColumn<RequestItem, String> colModalName;
    @FXML private TableColumn<RequestItem, Number> colModalQty;
    @FXML private TableColumn<RequestItem, Void> colModalRemove;
    @FXML private Button btnCancelModal;
    @FXML private Button btnSubmitModal;

    private final RequestService requestService = new RequestService();
    private final RoomService roomService = new RoomService();
    private final ComponentService componentService = new ComponentService();
    private final AuthService authService = new AuthService();

    private final ObservableList<RequestItem> lineItems = FXCollections.observableArrayList();
    private List<Room> rooms = List.of();
    private List<Component> components = List.of();
    /** Ο υπεύθυνος της αίθουσας προέλευσης, όπως τον βρήκαμε στη βάση. */
    private AppUser sourceResponsible;
    /**
     * Η αίθουσα του καθηγητή, όταν το target είναι κλειδωμένο. null = ελεύθερη
     * επιλογή (ADMIN ή χρήστης χωρίς αίθουσα).
     */
    private Integer lockedTargetRoomId;

    @FXML
    private void initialize() {
        wire(btnCloseModal, this::onCloseModal);
        wire(btnAddLineItem, this::onAddLineItem);
        wire(btnCancelModal, this::onCancel);
        wire(btnSubmitModal, this::onSubmitRequest);

        setText(lblModalTitle, "Νέα αίτηση / κίνηση");
        setText(lblModalSubtitle, "Master-Detail: μία αίτηση με πολλές γραμμές εξαρτημάτων");

        configureForm();
        configureTable();
        refreshTotals();
    }

    // ------------------------------------------------------------------
    // Φόρμα
    // ------------------------------------------------------------------

    private void configureForm() {
        if (cmbActionType != null) {
            List<String> actionLabels = new ArrayList<>(Labels.actionTypes());
            // Τα αιτήματα παροχής υλικού είναι μόνο για LAB_MANAGER/ADMIN.
            if (SessionContext.isProfessor()) {
                actionLabels.remove(Labels.action(ActionType.UNIVERSITY_SHORTAGE));
            }
            cmbActionType.setItems(FXCollections.observableArrayList(actionLabels));
            cmbActionType.getSelectionModel().select(0);
            cmbActionType.setOnAction(event -> applyActionRules());
        }

        try {
            rooms = roomService.findAll();
            components = componentService.findAllForLookup();
        } catch (RuntimeException error) {
            FxDialogs.error("Νέα αίτηση", error);
            rooms = List.of();
            components = List.of();
        }

        List<String> roomLabels = new ArrayList<>();
        for (Room room : rooms) {
            roomLabels.add(room.getRoomCode() + " — " + (room.getName() == null ? "" : room.getName()));
        }
        Integer ownRoomId = SessionContext.getRoomId();
        if (cmbSourceRoom != null) {
            cmbSourceRoom.setItems(FXCollections.observableArrayList(roomLabels));
            // Ο LAB_MANAGER ξεκινά από τη δική του αίθουσα, ο καθηγητής διαλέγει πηγή.
            if (ownRoomId != null && SessionContext.isLabManager()) {
                selectRoom(cmbSourceRoom, ownRoomId);
            }
            // Ο παραλήπτης είναι ο υπεύθυνος της πηγής. Κάθε αλλαγή τον ξαναδιαβάζει.
            cmbSourceRoom.getSelectionModel().selectedIndexProperty().addListener(
                    (observable, oldIndex, newIndex) -> applySourceRoomResponsible());
        }
        if (cmbTargetRoom != null) {
            cmbTargetRoom.setItems(FXCollections.observableArrayList(roomLabels));
            // Ο καθηγητής και ο LAB_MANAGER έχουν κλειδωμένο target τη δική τους αίθουσα.
            if (ownRoomId != null
                    && (SessionContext.isProfessor() || SessionContext.isLabManager())) {
                lockedTargetRoomId = ownRoomId;
                selectRoom(cmbTargetRoom, ownRoomId);
            } else {
                cmbTargetRoom.getSelectionModel().clearSelection();
            }
        }

        List<String> componentLabels = new ArrayList<>();
        for (Component component : components) {
            componentLabels.add(component.getComponentCode() + " — " + component.getName());
        }
        if (cmbSelectComponent != null) {
            cmbSelectComponent.setItems(FXCollections.observableArrayList(componentLabels));
            cmbSelectComponent.getSelectionModel().selectFirst();
        }

        if (txtRecipient != null) {
            // Καθαρίζουμε το παλιό δείγμα του FXML. Το γεμίζει η πηγή.
            txtRecipient.clear();
            txtRecipient.setPromptText("Συμπληρώνεται από την αίθουσα προέλευσης");
        }
        if (txtItemQuantity != null) {
            txtItemQuantity.setText("1");
        }

        applyActionRules();
        applySourceRoomResponsible();
    }

    private void applyActionRules() {
        ActionType action = Labels.actionOf(cmbActionType == null ? null : cmbActionType.getValue());
        if (action == null) {
            return;
        }
        boolean needsSource = action == ActionType.INTER_ROOM_SUPPLY
                || action == ActionType.DESTRUCTION
                || action == ActionType.RESERVATION;
        boolean needsTarget = action == ActionType.INTER_ROOM_SUPPLY
                || action == ActionType.RECEIPT
                || action == ActionType.UNIVERSITY_SHORTAGE;

        if (cmbSourceRoom != null) {
            cmbSourceRoom.setDisable(!needsSource);
            if (!needsSource) {
                cmbSourceRoom.getSelectionModel().clearSelection();
            }
        }
        if (cmbTargetRoom != null) {
            boolean locked = lockedTargetRoomId != null;
            cmbTargetRoom.setDisable(!needsTarget || locked);
            if (!needsTarget) {
                cmbTargetRoom.getSelectionModel().clearSelection();
            } else if (locked) {
                // Αν χρειάζεται target, ο καθηγητής/LAB_MANAGER ξαναπαίρνει την αίθουσά του.
                selectRoom(cmbTargetRoom, lockedTargetRoomId);
            }
        }
    }

    /**
     * Διαβάζει τον υπεύθυνο της αίθουσας προέλευσης και τον βάζει παραλήπτη.
     * Καλείται όταν αλλάζει η πηγή. Αν δεν υπάρχει υπεύθυνος, μένει κενό και στο
     * submit πέφτουμε στον default (ADMIN).
     */
    private void applySourceRoomResponsible() {
        Room source = selectedRoom(cmbSourceRoom, rooms);
        if (source == null) {
            sourceResponsible = null;
            if (txtRecipient != null) {
                txtRecipient.clear();
            }
            return;
        }
        try {
            AppUser responsible = roomService.findResponsibleUser(source.getRoomId());
            sourceResponsible = responsible;
            if (txtRecipient != null) {
                txtRecipient.setText(responsible == null ? "" : Labels.personName(responsible));
            }
        } catch (RuntimeException error) {
            sourceResponsible = null;
            if (txtRecipient != null) {
                txtRecipient.clear();
            }
            FxDialogs.error("Υπεύθυνος αίθουσας", error);
        }
    }

    private void configureTable() {
        if (tblModalLineItems == null) {
            return;
        }
        colModalCode.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null || cd.getValue().getComponent() == null
                        ? "" : cd.getValue().getComponent().getComponentCode()));
        colModalName.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null || cd.getValue().getComponent() == null
                        ? "" : cd.getValue().getComponent().getName()));
        colModalQty.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<Number>(
                cd.getValue() == null ? 0 : cd.getValue().getQuantity()));
        colModalRemove.setCellFactory(column -> new TableCell<RequestItem, Void>() {
            private final Button remove = new Button("✕");

            {
                remove.getStyleClass().add("btn-remove");
                remove.setOnAction(event -> {
                    int index = getIndex();
                    if (index >= 0 && index < getTableView().getItems().size()) {
                        lineItems.remove(getTableView().getItems().get(index));
                        refreshTotals();
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : remove);
            }
        });

        tblModalLineItems.setItems(lineItems);
        tblModalLineItems.setPlaceholder(new Label("Δεν έχουν προστεθεί γραμμές."));
    }

    // ------------------------------------------------------------------
    // Line items
    // ------------------------------------------------------------------

    @FXML
    private void onAddLineItem() {
        Component component = selectedComponent();
        if (component == null) {
            FxDialogs.warn("Γραμμή αίτησης", "Επιλέξτε εξάρτημα.");
            return;
        }
        Integer quantity = parsePositive(txtItemQuantity == null ? null : txtItemQuantity.getText());
        if (quantity == null) {
            FxDialogs.warn("Γραμμή αίτησης", "Δώστε θετική ακέραια ποσότητα.");
            return;
        }

        for (RequestItem existing : lineItems) {
            if (existing.getComponent() != null
                    && component.getComponentId().equals(existing.getComponent().getComponentId())) {
                existing.setQuantity(existing.getQuantity() + quantity);
                if (tblModalLineItems != null) {
                    tblModalLineItems.refresh();
                }
                if (txtItemQuantity != null) {
                    txtItemQuantity.clear();
                }
                refreshTotals();
                return;
            }
        }

        RequestItem item = new RequestItem();
        item.setComponent(component);
        item.setQuantity(quantity);
        lineItems.add(item);
        if (txtItemQuantity != null) {
            txtItemQuantity.clear();
        }
        refreshTotals();
    }

    private void refreshTotals() {
        long total = 0L;
        for (RequestItem item : lineItems) {
            total += item.getQuantity() == null ? 0 : item.getQuantity();
        }
        setText(lblItemsAdded, lineItems.size() + (lineItems.size() == 1 ? " γραμμή" : " γραμμές"));
        setText(lblTotalUnits, Formatters.number(total) + " μονάδες");
    }

    // ------------------------------------------------------------------
    // Submit / cancel
    // ------------------------------------------------------------------

    @FXML
    private void onSubmitRequest() {
        ActionType action = Labels.actionOf(cmbActionType == null ? null : cmbActionType.getValue());
        if (action == null) {
            FxDialogs.warn("Υποβολή", "Επιλέξτε τύπο ενέργειας.");
            return;
        }
        if (lineItems.isEmpty()) {
            FxDialogs.warn("Υποβολή", "Προσθέστε τουλάχιστον μία γραμμή.");
            return;
        }

        Room source = selectedRoom(cmbSourceRoom, rooms);
        Room target = selectedRoom(cmbTargetRoom, rooms);
        String recipientText = txtRecipient == null ? null : txtRecipient.getText();
        String content = txtNotes == null ? null : txtNotes.getText();

        try {
            AppUser recipient;
            if (sourceResponsible != null) {
                // Τον βρήκαμε όταν διαλέξαμε πηγή, δεν ψάχνουμε ξανά με το κείμενο.
                recipient = sourceResponsible;
            } else if (recipientText != null && !recipientText.isBlank()) {
                recipient = authService.findByUsernameOrName(recipientText);
                if (recipient == null) {
                    FxDialogs.warn("Υποβολή", "Ο παραλήπτης «" + recipientText.strip() + "» δεν βρέθηκε.");
                    return;
                }
            } else {
                recipient = authService.findDefaultRecipient();
            }

            List<CreateRequestCommand.Line> lines = new ArrayList<>();
            for (RequestItem item : lineItems) {
                lines.add(new CreateRequestCommand.Line(
                        item.getComponent().getComponentId(), item.getQuantity()));
            }

            CreateRequestCommand command = new CreateRequestCommand(
                    action,
                    SessionContext.getUserId(),
                    recipient == null ? null : recipient.getUserId(),
                    source == null ? null : source.getRoomId(),
                    target == null ? null : target.getRoomId(),
                    content,
                    lines);

            Integer reportId = requestService.create(command);
            FxDialogs.info("Υποβολή", "Η αίτηση #" + reportId + " δημιουργήθηκε με "
                    + lines.size() + " γραμμές και βρίσκεται σε κατάσταση PENDING.");
            closeModal();
        } catch (RuntimeException error) {
            FxDialogs.error("Υποβολή αίτησης", error);
        }
    }

    @FXML
    private void onCloseModal() {
        closeModal();
    }

    @FXML
    private void onCancel() {
        closeModal();
    }

    private void closeModal() {
        if (pnlCreateRequest != null && pnlCreateRequest.getScene() != null) {
            Stage stage = (Stage) pnlCreateRequest.getScene().getWindow();
            stage.close();
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private Component selectedComponent() {
        if (cmbSelectComponent == null) {
            return null;
        }
        int index = cmbSelectComponent.getSelectionModel().getSelectedIndex();
        if (index < 0 || index >= components.size()) {
            return null;
        }
        return components.get(index);
    }

    private static Room selectedRoom(ComboBox<String> combo, List<Room> rooms) {
        if (combo == null) {
            return null;
        }
        int index = combo.getSelectionModel().getSelectedIndex();
        if (index < 0 || index >= rooms.size()) {
            return null;
        }
        return rooms.get(index);
    }

    private void selectRoom(ComboBox<String> combo, Integer roomId) {
        if (combo == null || roomId == null) {
            return;
        }
        for (int i = 0; i < rooms.size(); i++) {
            if (roomId.equals(rooms.get(i).getRoomId())) {
                combo.getSelectionModel().select(i);
                return;
            }
        }
    }

    private static Integer parsePositive(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            int value = Integer.parseInt(text.strip());
            return value > 0 ? value : null;
        } catch (NumberFormatException error) {
            return null;
        }
    }

    private static void setText(Label label, String value) {
        if (label != null) {
            label.setText(value);
        }
    }

    private static void wire(Button button, Runnable action) {
        if (button != null) {
            button.setOnAction(event -> action.run());
        }
    }
}
