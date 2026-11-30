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
            cmbActionType.setItems(FXCollections.observableArrayList(Labels.actionTypes()));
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
        if (cmbSourceRoom != null) {
            cmbSourceRoom.setItems(FXCollections.observableArrayList(roomLabels));
            Integer ownRoomId = SessionContext.getRoomId();
            if (ownRoomId != null) {
                selectRoom(cmbSourceRoom, ownRoomId);
            }
        }
        if (cmbTargetRoom != null) {
            cmbTargetRoom.setItems(FXCollections.observableArrayList(roomLabels));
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
            txtRecipient.setPromptText("username ή ονοματεπώνυμο (κενό → ADMIN)");
        }
        if (txtItemQuantity != null) {
            txtItemQuantity.setText("1");
        }

        applyActionRules();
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
            cmbTargetRoom.setDisable(!needsTarget);
            if (!needsTarget) {
                cmbTargetRoom.getSelectionModel().clearSelection();
            }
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
            if (recipientText != null && !recipientText.isBlank()) {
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
