package com.example.compview.controllers;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * Controller του {@code Dashboard.fxml} (root: {@code ScrollPane scrDashboard}).
 * Τα TableView/TableColumn χρησιμοποιούν raw types μέχρι να υπάρξουν τα model classes.
 */
public class DashboardController {

    @FXML private ScrollPane scrDashboard;
    @FXML private VBox containerDashboard;
    @FXML private HBox pnlPageHeader;
    @FXML private Label lblPageTitle;
    @FXML private Label lblPageSubtitle;
    @FXML private ComboBox<String> cmbRoomFilter;
    @FXML private Button btnNewRequest;
    @FXML private HBox pnlKpiRow;
    @FXML private VBox pnlKpiComponents;
    @FXML private Label lblTotalComponents;
    @FXML private VBox pnlKpiUnits;
    @FXML private Label lblTotalUnits;
    @FXML private VBox pnlKpiPending;
    @FXML private Label lblPendingRequests;
    @FXML private VBox pnlKpiLowStock;
    @FXML private Label lblLowStockCount;
    @FXML private HBox pnlMiddleRow;
    @FXML private VBox pnlStockDistribution;
    @FXML private Label lblTotalLabs;
    @FXML private HBox containerChartArea;
    @FXML private GridPane pnlChartYAxis;
    @FXML private HBox containerChartBars;
    @FXML private VBox pnlNeedsAttention;
    @FXML private Label lblPendingBadge;
    @FXML private VBox containerAttentionList;
    @FXML private Label lblReqId1;
    @FXML private Label lblReqId2;
    @FXML private Label lblReqId3;
    @FXML private Label lblReqType1;
    @FXML private Label lblReqType2;
    @FXML private Label lblReqType3;
    @FXML private Label lblReqMeta1;
    @FXML private Label lblReqMeta2;
    @FXML private Label lblReqMeta3;
    @FXML private Button btnOpenRequest1;
    @FXML private Button btnOpenRequest2;
    @FXML private Button btnOpenRequest3;
    @FXML private Button btnReviewAllRequests;
    @FXML private SplitPane splitBottom;
    @FXML private VBox pnlRecentMovements;
    @FXML private Button btnViewAllMovements;
    @FXML private TableView tblRecentMovements;
    @FXML private TableColumn colMovId;
    @FXML private TableColumn colMovType;
    @FXML private TableColumn colRoute;
    @FXML private TableColumn colUnits;
    @FXML private TableColumn colMovStatusBadge;
    @FXML private VBox pnlLowStockWatchlist;
    @FXML private Label lblLowStockRoom;
    @FXML private TableView tblLowStockWatchlist;
    @FXML private TableColumn colCode;
    @FXML private TableColumn colName;
    @FXML private TableColumn colRoom;
    @FXML private TableColumn colQuantity;
    @FXML private TableColumn colMinThreshold;
    @FXML private TableColumn colStatusBadge;
    @FXML private TableColumn colAction;

    @FXML
    private void initialize() {
        // Το FXML δεν δηλώνει onAction — τα κουμπιά συνδέονται εδώ.
        wire(btnNewRequest, this::onNewRequest);
        wire(btnOpenRequest1, this::onOpenRequest);
        wire(btnOpenRequest2, this::onOpenRequest);
        wire(btnOpenRequest3, this::onOpenRequest);
        wire(btnReviewAllRequests, this::onReviewAllRequests);
        wire(btnViewAllMovements, this::onViewAllMovements);
    }

    @FXML
    private void onNewRequest() {
        System.out.println("[Dashboard] onNewRequest()");
        openCreateRequestModal();
    }

    @FXML
    private void onOpenRequest() {
        System.out.println("[Dashboard] onOpenRequest()");
    }

    @FXML
    private void onReviewAllRequests() {
        System.out.println("[Dashboard] onReviewAllRequests()");
    }

    @FXML
    private void onViewAllMovements() {
        System.out.println("[Dashboard] onViewAllMovements()");
    }

    @FXML
    private void onOpenRoomInventory() {
        System.out.println("[Dashboard] onOpenRoomInventory()");
    }

    // ------------------------------------------------------------------
    // Modal: CreateRequestMovement.fxml
    // ------------------------------------------------------------------

    private void openCreateRequestModal() {
        try {
            FXMLLoader loader = new FXMLLoader(DashboardController.class.getResource("/fxml/CreateRequestMovement.fxml"));
            // Το CreateRequestMovement.fxml δεν δηλώνει fx:controller.
            loader.setController(new CreateRequestMovementController());
            Parent root = loader.load();

            Scene scene = new Scene(root);
            var css = DashboardController.class.getResource("/css/styles.css");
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
            System.err.println("[Dashboard] Αποτυχία φόρτωσης του CreateRequestMovement.fxml");
            e.printStackTrace();
        }
    }

    private static void wire(Button button, Runnable action) {
        if (button != null) {
            button.setOnAction(event -> action.run());
        }
    }
}
