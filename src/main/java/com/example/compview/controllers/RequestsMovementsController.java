package com.example.compview.controllers;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * Controller του {@code RequestsMovements.fxml} (root: {@code VBox containerRequestsMovements}).
 * Τα TableView/TableColumn χρησιμοποιούν raw types μέχρι να υπάρξουν τα model classes.
 */
public class RequestsMovementsController {

    @FXML private VBox containerRequestsMovements;
    @FXML private HBox pnlPageHeader;
    @FXML private HBox pnlTabBar;
    @FXML private HBox pnlListToolbar;
    @FXML private Label lblPageTitle;
    @FXML private Label lblPageSubtitle;
    @FXML private Button btnNewRequest;
    @FXML private Button btnTabAll;
    @FXML private Button btnTabIncoming;
    @FXML private Button btnTabSent;
    @FXML private Button btnTabShortage;
    @FXML private Label lblRequestCount;
    @FXML private Label lblScopePeriod;
    @FXML private ComboBox<String> cmbStatusFilter;
    @FXML private Button btnExportRequests;
    @FXML private SplitPane splitRequests;
    @FXML private VBox pnlRequestList;
    @FXML private TableView tblRequests;
    @FXML private TableColumn colReqId;
    @FXML private TableColumn colActionType;
    @FXML private TableColumn colRequester;
    @FXML private TableColumn colRecipient;
    @FXML private TableColumn colSourceRoom;
    @FXML private TableColumn colTargetRoom;
    @FXML private TableColumn colCreatedAt;
    @FXML private TableColumn colStatus;
    @FXML private HBox pnlListFooter;
    @FXML private Label lblShowingRange;
    @FXML private Label lblPageIndicator;
    @FXML private Button btnPrevPage;
    @FXML private Button btnNextPage;
    @FXML private VBox pnlRequestDetail;
    @FXML private HBox pnlRequestHeader;
    @FXML private HBox pnlRequestBody;
    @FXML private HBox pnlRequestActions;
    @FXML private Label lblRequestId;
    @FXML private Label lblRequestStatus;
    @FXML private Label lblRequestType;
    @FXML private Label lblSubmittedAt;
    @FXML private VBox pnlJustification;
    @FXML private VBox pnlLineItems;
    @FXML private Label lblJustification;
    @FXML private Label lblRequestedBy;
    @FXML private Label lblResponsible;
    @FXML private Label lblSourceStock;
    @FXML private TableView tblRequestItems;
    @FXML private TableColumn colItemCode;
    @FXML private TableColumn colItemName;
    @FXML private TableColumn colReqQuantity;
    @FXML private TableColumn colAvailableStock;
    @FXML private Label lblReviewerRole;
    @FXML private Label lblReviewNote;
    @FXML private Button btnReject;
    @FXML private Button btnApprove;

    @FXML
    private void initialize() {
        wire(btnNewRequest, this::onNewRequest);
        wire(btnTabAll, this::onSelectTab);
        wire(btnTabIncoming, this::onSelectTab);
        wire(btnTabSent, this::onSelectTab);
        wire(btnTabShortage, this::onSelectTab);
        wire(btnExportRequests, this::onExportRequests);
        wire(btnPrevPage, this::onPreviousPage);
        wire(btnNextPage, this::onNextPage);
        wire(btnReject, this::onRejectRequest);
        wire(btnApprove, this::onApproveRequest);
    }

    @FXML
    private void onNewRequest() {
        System.out.println("[RequestsMovements] onNewRequest()");
        openCreateRequestModal();
    }

    @FXML
    private void onSelectTab() {
        System.out.println("[RequestsMovements] onSelectTab()");
    }

    @FXML
    private void onExportRequests() {
        System.out.println("[RequestsMovements] onExportRequests()");
    }

    @FXML
    private void onPreviousPage() {
        System.out.println("[RequestsMovements] onPreviousPage()");
    }

    @FXML
    private void onNextPage() {
        System.out.println("[RequestsMovements] onNextPage()");
    }

    @FXML
    private void onRejectRequest() {
        System.out.println("[RequestsMovements] onRejectRequest()");
    }

    @FXML
    private void onApproveRequest() {
        System.out.println("[RequestsMovements] onApproveRequest()");
    }

    @FXML
    private void onRequestSelected() {
        System.out.println("[RequestsMovements] onRequestSelected()");
    }

    // ------------------------------------------------------------------
    // Modal: CreateRequestMovement.fxml
    // ------------------------------------------------------------------

    private void openCreateRequestModal() {
        try {
            FXMLLoader loader = new FXMLLoader(RequestsMovementsController.class.getResource("/fxml/CreateRequestMovement.fxml"));
            // Το CreateRequestMovement.fxml δεν δηλώνει fx:controller.
            loader.setController(new CreateRequestMovementController());
            Parent root = loader.load();

            Scene scene = new Scene(root);
            var css = RequestsMovementsController.class.getResource("/css/styles.css");
            if (css != null) {
                scene.getStylesheets().add(css.toExternalForm());
            }

            Stage modal = new Stage();
            modal.initModality(Modality.APPLICATION_MODAL);
            if (btnNewRequest != null && btnNewRequest.getScene() != null) {
                modal.initOwner(btnNewRequest.getScene().getWindow());
            }
            modal.setTitle("Create Request / Movement");
            modal.setScene(scene);
            modal.showAndWait();
        } catch (IOException e) {
            System.err.println("[RequestsMovements] Αποτυχία φόρτωσης του CreateRequestMovement.fxml");
            e.printStackTrace();
        }
    }

    private static void wire(Button button, Runnable action) {
        if (button != null) {
            button.setOnAction(event -> action.run());
        }
    }
}
