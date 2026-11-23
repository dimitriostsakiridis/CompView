package com.example.compview.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Controller του {@code CreateRequestMovement.fxml} (root: {@code VBox pnlCreateRequest}),
 * που ανοίγει ως modal dialog πάνω από το Dashboard ή το RequestsMovements.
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
    @FXML private TableView tblModalLineItems;
    @FXML private TableColumn colModalCode;
    @FXML private TableColumn colModalName;
    @FXML private TableColumn colModalQty;
    @FXML private TableColumn colModalRemove;
    @FXML private Button btnCancelModal;
    @FXML private Button btnSubmitModal;

    @FXML
    private void initialize() {
        wire(btnCloseModal, this::onCloseModal);
        wire(btnAddLineItem, this::onAddLineItem);
        wire(btnCancelModal, this::onCancel);
        wire(btnSubmitModal, this::onSubmitRequest);
    }

    @FXML
    private void onCloseModal() {
        System.out.println("[CreateRequestMovement] onCloseModal()");
        closeModal();
    }

    @FXML
    private void onAddLineItem() {
        System.out.println("[CreateRequestMovement] onAddLineItem()");
    }

    @FXML
    private void onCancel() {
        System.out.println("[CreateRequestMovement] onCancel()");
        closeModal();
    }

    @FXML
    private void onSubmitRequest() {
        System.out.println("[CreateRequestMovement] onSubmitRequest()");
    }

    private void closeModal() {
        if (pnlCreateRequest != null && pnlCreateRequest.getScene() != null) {
            Stage stage = (Stage) pnlCreateRequest.getScene().getWindow();
            stage.close();
        }
    }

    private static void wire(Button button, Runnable action) {
        if (button != null) {
            button.setOnAction(event -> action.run());
        }
    }
}
