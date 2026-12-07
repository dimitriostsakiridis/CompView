package com.example.compview.controllers;

import com.example.compview.dto.DashboardStats;
import com.example.compview.dto.RoomStock;
import com.example.compview.dto.StockMovement;
import com.example.compview.model.ReportRequest;
import com.example.compview.model.Room;
import com.example.compview.model.RoomInventory;
import com.example.compview.service.DashboardService;
import com.example.compview.service.RoomService;
import com.example.compview.service.SessionContext;
import com.example.compview.util.FxDialogs;
import com.example.compview.util.Formatters;
import com.example.compview.util.Labels;
import com.example.compview.util.NavTarget;
import com.example.compview.util.Navigation;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Controller του {@code Dashboard.fxml} (root: {@code ScrollPane scrDashboard}).
 *
 * <p>Φορτώνει πραγματικούς δείκτες από τη βάση μέσω {@link DashboardService}: σύνολο
 * εξαρτημάτων/μονάδων, εκκρεμείς αιτήσεις, χαμηλό απόθεμα, κατανομή ανά αίθουσα και
 * τις 3 πιο πρόσφατες εκκρεμείς αιτήσεις.</p>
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
    @FXML private TableView<StockMovement> tblRecentMovements;
    @FXML private TableColumn<StockMovement, String> colMovId;
    @FXML private TableColumn<StockMovement, String> colMovType;
    @FXML private TableColumn<StockMovement, String> colRoute;
    @FXML private TableColumn<StockMovement, Number> colUnits;
    @FXML private TableColumn<StockMovement, String> colMovStatusBadge;
    @FXML private VBox pnlLowStockWatchlist;
    @FXML private Label lblLowStockRoom;
    @FXML private TableView<RoomInventory> tblLowStockWatchlist;
    @FXML private TableColumn<RoomInventory, String> colCode;
    @FXML private TableColumn<RoomInventory, String> colName;
    @FXML private TableColumn<RoomInventory, String> colRoom;
    @FXML private TableColumn<RoomInventory, Number> colQuantity;
    @FXML private TableColumn<RoomInventory, Number> colMinThreshold;
    @FXML private TableColumn<RoomInventory, String> colStatusBadge;
    @FXML private TableColumn<RoomInventory, Void> colAction;

    private final DashboardService dashboardService = new DashboardService();
    private final RoomService roomService = new RoomService();

    private List<Room> rooms = List.of();
    private List<ReportRequest> attention = List.of();
    private long pendingCount;

    @FXML
    private void initialize() {
        wire(btnNewRequest, this::onNewRequest);
        wire(btnOpenRequest1, () -> openAttention(0));
        wire(btnOpenRequest2, () -> openAttention(1));
        wire(btnOpenRequest3, () -> openAttention(2));
        wire(btnReviewAllRequests, this::onReviewAllRequests);
        wire(btnViewAllMovements, this::onViewAllMovements);
        configureTables();
        configureRoomFilter();
        refresh();
    }

    // ------------------------------------------------------------------
    // Data
    // ------------------------------------------------------------------

    private void refresh() {
        try {
            Integer roomId = selectedRoomId();
            // Οι κάρτες αποθέματος δείχνουν όποια αίθουσα διαλέξει ο χρήστης.
            // Ο LAB_MANAGER βλέπει μόνο τα αιτήματα που αφορούν τη δική του αίθουσα.
            Integer requestRoomId = SessionContext.isLabManager()
                    ? SessionContext.getRoomId() : roomId;
            DashboardStats stats = dashboardService.stats(roomId, requestRoomId);
            pendingCount = stats.pendingRequests();

            setText(lblTotalComponents, Formatters.number(stats.totalComponents()));
            setText(lblTotalUnits, Formatters.number(stats.totalUnits()));
            setText(lblPendingRequests, Formatters.number(stats.pendingRequests()));
            setText(lblLowStockCount, Formatters.number(stats.lowStockCount()));
            setText(lblTotalLabs, Formatters.number(stats.totalLabs()));
            setText(lblPendingBadge, Formatters.number(stats.pendingRequests()));

            renderDistribution(stats.roomDistribution());
            renderAttention(dashboardService.requestsNeedingAttention(3, requestRoomId));
            renderMovements(dashboardService.recentMovements(8, requestRoomId));
            renderLowStock(dashboardService.lowStockWatchlist(roomId, 8));
            setText(lblLowStockRoom, roomId == null
                    ? "Όλες οι αίθουσες"
                    : roomName(roomId));
        } catch (RuntimeException error) {
            FxDialogs.error("Dashboard", error);
        }
    }

    private void renderMovements(List<StockMovement> movements) {
        if (tblRecentMovements == null) {
            return;
        }
        tblRecentMovements.setItems(FXCollections.observableArrayList(movements));
        tblRecentMovements.setPlaceholder(new Label("Δεν υπάρχουν κινήσεις ακόμη."));
    }

    private void renderLowStock(List<RoomInventory> rows) {
        if (tblLowStockWatchlist == null) {
            return;
        }
        tblLowStockWatchlist.setItems(FXCollections.observableArrayList(rows));
        tblLowStockWatchlist.setPlaceholder(new Label("Κανένα εξάρτημα κάτω από το όριο."));
    }

    private void renderAttention(List<ReportRequest> requests) {
        attention = requests == null ? List.of() : requests;

        Label[] ids = {lblReqId1, lblReqId2, lblReqId3};
        Label[] types = {lblReqType1, lblReqType2, lblReqType3};
        Label[] metas = {lblReqMeta1, lblReqMeta2, lblReqMeta3};
        Button[] buttons = {btnOpenRequest1, btnOpenRequest2, btnOpenRequest3};

        for (int i = 0; i < 3; i++) {
            ReportRequest request = i < attention.size() ? attention.get(i) : null;
            setText(ids[i], request == null ? Labels.EMPTY : "#" + request.getReportId());
            setText(types[i], request == null ? "Κανένα εκκρεμές αίτημα" : Labels.action(request.getActionType()));
            setText(metas[i], request == null
                    ? ""
                    : Labels.route(request) + " · " + Formatters.relative(request.getCreatedAt()));
            if (buttons[i] != null) {
                buttons[i].setDisable(request == null);
            }
        }
        if (lblPendingBadge != null && attention.isEmpty()) {
            lblPendingBadge.setText("0");
        }
    }

    /** Κατανομή αποθέματος ανά αίθουσα: μπάρες με inline style (χωρίς αλλαγή CSS). */
    private void renderDistribution(List<RoomStock> stocks) {
        if (containerChartBars == null) {
            return;
        }
        containerChartBars.getChildren().clear();
        containerChartBars.setAlignment(Pos.BOTTOM_LEFT);
        containerChartBars.setSpacing(18);
        if (stocks == null || stocks.isEmpty()) {
            containerChartBars.getChildren().add(new Label("Δεν υπάρχουν δεδομένα αποθέματος."));
            return;
        }

        long max = 1L;
        for (RoomStock stock : stocks) {
            long quantity = stock.quantity() == null ? 0L : stock.quantity();
            max = Math.max(max, quantity);
        }
        for (RoomStock stock : stocks) {
            long quantity = stock.quantity() == null ? 0L : stock.quantity();
            double height = 26.0 + (quantity / (double) max) * 150.0;

            Region bar = new Region();
            bar.setPrefSize(38, height);
            bar.setMinSize(38, height);
            bar.setMaxSize(38, height);
            String color = stock.belowThreshold() ? "#e8a33d" : "#4f7cff";
            bar.setStyle("-fx-background-color: " + color + "; -fx-background-radius: 6 6 0 0;");
            Tooltip.install(bar, new Tooltip(stock.roomCode() + " · " + quantity
                    + " μονάδες (όριο " + stock.threshold() + ")"));

            Label value = new Label(Formatters.number(quantity));
            value.getStyleClass().add("caption");
            Label code = new Label(stock.roomCode());
            code.getStyleClass().add("caption");

            VBox column = new VBox(4, value, bar, code);
            column.setAlignment(Pos.BOTTOM_CENTER);
            containerChartBars.getChildren().add(column);
        }
    }

    // ------------------------------------------------------------------
    // Configuration
    // ------------------------------------------------------------------

    private void configureRoomFilter() {
        if (cmbRoomFilter == null) {
            return;
        }
        try {
            rooms = roomService.findAll();
        } catch (RuntimeException error) {
            FxDialogs.error("Φίλτρο αίθουσας", error);
            rooms = List.of();
        }
        List<String> labels = new ArrayList<>();
        labels.add("Όλες οι αίθουσες");
        for (Room room : rooms) {
            labels.add(room.getRoomCode() + " — " + (room.getName() == null ? "" : room.getName()));
        }
        cmbRoomFilter.setItems(FXCollections.observableArrayList(labels));
        cmbRoomFilter.getSelectionModel().selectFirst();
        cmbRoomFilter.setOnAction(event -> refresh());
    }

    private void configureTables() {
        if (tblRecentMovements != null) {
            colMovId.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null ? "" : "#" + cd.getValue().reportId()));
            colMovType.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null ? "" : Labels.action(cd.getValue().actionType())));
            colRoute.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null ? Labels.EMPTY : cd.getValue().route()));
            colUnits.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<Number>(
                    cd.getValue() == null ? 0 : cd.getValue().units()));
            colMovStatusBadge.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null ? "" : Labels.status(cd.getValue().status())));
            styleBadgeColumn(colMovStatusBadge,
                    movement -> Labels.statusBadgeStyle(movement.status()));
        }

        if (tblLowStockWatchlist != null) {
            colCode.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null || cd.getValue().getComponent() == null
                            ? "" : cd.getValue().getComponent().getComponentCode()));
            colName.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null || cd.getValue().getComponent() == null
                            ? "" : cd.getValue().getComponent().getName()));
            colRoom.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null || cd.getValue().getRoom() == null
                            ? "" : cd.getValue().getRoom().getRoomCode()));
            colQuantity.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<Number>(
                    cd.getValue() == null ? 0 : cd.getValue().getTotalQuantity()));
            colMinThreshold.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<Number>(
                    cd.getValue() == null ? 0 : cd.getValue().getMinThreshold()));
            colStatusBadge.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    Labels.inventoryState(cd.getValue())));
            styleBadgeColumn(colStatusBadge, Labels::inventoryBadgeStyle);
            configureActionColumn();
        }
    }

    private void configureActionColumn() {
        if (colAction == null) {
            return;
        }
        colAction.setCellFactory(column -> new TableCell<RoomInventory, Void>() {
            private final Button button = new Button("Άνοιγμα");

            {
                button.getStyleClass().add("btn-table-action");
                button.setOnAction(event -> {
                    int index = getIndex();
                    if (index >= 0 && index < getTableView().getItems().size()) {
                        openInventory(getTableView().getItems().get(index));
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : button);
            }
        });
    }

    private <T> void styleBadgeColumn(TableColumn<T, String> column, Function<T, String> styleForRow) {
        if (column == null) {
            return;
        }
        column.setCellFactory(col -> new TableCell<T, String>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                T row = getTableRow() == null ? null : getTableRow().getItem();
                String style = row == null ? "badge-neutral" : styleForRow.apply(row);
                Label badge = new Label(value);
                badge.getStyleClass().addAll("badge", style);
                setGraphic(badge);
                setText(null);
            }
        });
    }

    // ------------------------------------------------------------------
    // Actions
    // ------------------------------------------------------------------

    @FXML
    private void onNewRequest() {
        openCreateRequestModal();
    }

    @FXML
    private void onOpenRequest() {
        openAttention(0);
    }

    @FXML
    private void onReviewAllRequests() {
        Navigation.go(NavTarget.REQUESTS);
    }

    @FXML
    private void onViewAllMovements() {
        Navigation.go(NavTarget.DYNAMIC_SEARCH);
    }

    @FXML
    private void onOpenRoomInventory() {
        Navigation.go(NavTarget.ROOM_INVENTORY);
    }

    private void openAttention(int index) {
        if (index < 0 || index >= attention.size()) {
            return;
        }
        Navigation.go(NavTarget.REQUESTS, attention.get(index).getReportId());
    }

    private void openInventory(RoomInventory inventory) {
        if (inventory == null || inventory.getRoom() == null) {
            Navigation.go(NavTarget.ROOM_INVENTORY);
            return;
        }
        Navigation.go(NavTarget.ROOM_INVENTORY, inventory.getRoom().getRoomId());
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
            Window owner = window();
            if (owner != null) {
                modal.initOwner(owner);
            }
            modal.setTitle("Create Request / Movement");
            modal.setScene(scene);
            modal.showAndWait();
            // Μετά το κλείσιμο του modal, ανανέωση των δεικτών (μπορεί να υποβλήθηκε αίτηση).
            refresh();
        } catch (IOException error) {
            FxDialogs.error("Νέα αίτηση", "Αποτυχία φόρτωσης του CreateRequestMovement.fxml.");
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private Integer selectedRoomId() {
        if (cmbRoomFilter == null) {
            return null;
        }
        int index = cmbRoomFilter.getSelectionModel().getSelectedIndex();
        if (index <= 0 || index - 1 >= rooms.size()) {
            return null;
        }
        return rooms.get(index - 1).getRoomId();
    }

    private String roomName(Integer roomId) {
        for (Room room : rooms) {
            if (roomId.equals(room.getRoomId())) {
                return room.getRoomCode() + " · " + (room.getName() == null ? "" : room.getName());
            }
        }
        return Labels.EMPTY;
    }

    private Window window() {
        if (btnNewRequest != null && btnNewRequest.getScene() != null) {
            return btnNewRequest.getScene().getWindow();
        }
        return null;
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
