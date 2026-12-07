package com.example.compview.controllers;

import com.example.compview.dto.InventoryFilter;
import com.example.compview.dto.InventoryStats;
import com.example.compview.dto.Page;
import com.example.compview.model.Component;
import com.example.compview.model.Room;
import com.example.compview.model.RoomInventory;
import com.example.compview.service.ComponentService;
import com.example.compview.service.InventoryService;
import com.example.compview.service.RoomService;
import com.example.compview.service.SessionContext;
import com.example.compview.ui.ConcurrencyDemoDialog;
import com.example.compview.ui.InventoryEditorDialog;
import com.example.compview.util.CsvExporter;
import com.example.compview.util.FxDialogs;
import com.example.compview.util.Formatters;
import com.example.compview.util.Labels;
import com.example.compview.util.NavTarget;
import com.example.compview.util.Navigation;
import com.example.compview.util.PayloadAware;
import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Controller του {@code RoomInventory.fxml} (root: {@code VBox containerRoomInventory}).
 *
 * <p>Δυναμικά φίλτρα (αίθουσα, κατηγορία, κείμενο, «μόνο χαμηλό απόθεμα») με HQL,
 * pagination, KPIs και per-row ενέργειες: <b>Reserve</b> (REPEATABLE_READ +
 * PESSIMISTIC_WRITE), <b>Record Destruction</b>, <b>Request Supply</b> (stored
 * procedure). Με δεξί κλικ στον πίνακα: CRUD αποθέματος και η δοκιμή ταυτόχρονης
 * δέσμευσης.</p>
 */
public class RoomInventoryController implements PayloadAware {

    @FXML private VBox containerRoomInventory;
    @FXML private HBox pnlPageHeader;
    @FXML private Label lblPageTitle;
    @FXML private Label lblPageSubtitle;
    @FXML private Button btnExportCSV;
    @FXML private HBox pnlKpiRow;
    @FXML private VBox pnlKpiTypes;
    @FXML private VBox pnlKpiUnits;
    @FXML private VBox pnlKpiLow;
    @FXML private VBox pnlKpiOut;
    @FXML private Label lblComponentTypes;
    @FXML private Label lblUnitsInRoom;
    @FXML private Label lblLowStockItems;
    @FXML private Label lblOutOfStockItems;
    @FXML private VBox pnlFilterBar;
    @FXML private HBox pnlFilterRow;
    @FXML private HBox pnlFilterMeta;
    @FXML private ComboBox<String> cmbSelectRoom;
    @FXML private ComboBox<String> cmbCategory;
    @FXML private TextField txtSearch;
    @FXML private CheckBox chkLowStockOnly;
    @FXML private Label lblRoomResponsible;
    @FXML private VBox pnlInventoryTable;
    @FXML private TableView<RoomInventory> tblRoomInventory;
    @FXML private TableColumn<RoomInventory, String> colCode;
    @FXML private TableColumn<RoomInventory, String> colName;
    @FXML private TableColumn<RoomInventory, String> colTechSpecs;
    @FXML private TableColumn<RoomInventory, String> colCategory;
    @FXML private TableColumn<RoomInventory, Number> colQuantity;
    @FXML private TableColumn<RoomInventory, Number> colMinThreshold;
    @FXML private TableColumn<RoomInventory, String> colStatus;
    @FXML private TableColumn<RoomInventory, Void> colActions;
    @FXML private HBox pnlPagination;
    @FXML private Label lblShowingRange;
    @FXML private Button btnPagerPrev;
    @FXML private Button btnPage1;
    @FXML private Button btnPage2;
    @FXML private Button btnPageLast;
    @FXML private Button btnPagerNext;

    private static final int PAGE_SIZE = InventoryFilter.PAGE_SIZE;

    private final InventoryService inventoryService = new InventoryService();
    private final RoomService roomService = new RoomService();
    private final ComponentService componentService = new ComponentService();

    private final PauseTransition searchDebounce = new PauseTransition(Duration.millis(300));

    private List<Room> rooms = List.of();
    private int pageIndex;
    private long totalElements;

    @FXML
    private void initialize() {
        wire(btnExportCSV, this::onExportInventory);
        wire(btnPagerPrev, this::onPreviousPage);
        wire(btnPage1, () -> goToPage(0));
        wire(btnPage2, () -> goToPage(1));
        wire(btnPageLast, this::onLastPage);
        wire(btnPagerNext, this::onNextPage);

        configureFilters();
        configureTable();
        configureContextMenu();
        reload();
    }

    // ------------------------------------------------------------------
    // Payload (π.χ. «άνοιξε την αίθουσα 3» από άλλο view)
    // ------------------------------------------------------------------

    @Override
    public void onPayload(Object payload) {
        if (payload instanceof Integer roomId) {
            selectRoom(roomId);
            reload();
        }
    }

    // ------------------------------------------------------------------
    // Φίλτρα & πίνακας
    // ------------------------------------------------------------------

    private void configureFilters() {
        try {
            rooms = roomService.findAll();
            List<String> roomLabels = new ArrayList<>();
            roomLabels.add("Όλες οι αίθουσες");
            for (Room room : rooms) {
                roomLabels.add(room.getRoomCode() + " — " + (room.getName() == null ? "" : room.getName()));
            }
            if (cmbSelectRoom != null) {
                cmbSelectRoom.setItems(FXCollections.observableArrayList(roomLabels));
                cmbSelectRoom.getSelectionModel().selectFirst();
                cmbSelectRoom.setOnAction(event -> {
                    pageIndex = 0;
                    reload();
                });
            }

            List<String> categories = new ArrayList<>();
            categories.add("Όλες οι κατηγορίες");
            categories.addAll(componentService.findCategories());
            if (cmbCategory != null) {
                cmbCategory.setItems(FXCollections.observableArrayList(categories));
                cmbCategory.getSelectionModel().selectFirst();
                cmbCategory.setOnAction(event -> {
                    pageIndex = 0;
                    reload();
                });
            }
        } catch (RuntimeException error) {
            FxDialogs.error("Φίλτρα αποθέματος", error);
        }

        if (txtSearch != null) {
            txtSearch.setOnAction(event -> {
                pageIndex = 0;
                reload();
            });
            searchDebounce.setOnFinished(event -> {
                pageIndex = 0;
                reload();
            });
            txtSearch.textProperty().addListener((observable, oldValue, newValue) -> searchDebounce.playFromStart());
        }
        if (chkLowStockOnly != null) {
            chkLowStockOnly.selectedProperty().addListener((observable, oldValue, newValue) -> {
                pageIndex = 0;
                reload();
            });
        }
    }

    private void configureTable() {
        if (tblRoomInventory == null) {
            return;
        }
        colCode.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null || cd.getValue().getComponent() == null
                        ? "" : cd.getValue().getComponent().getComponentCode()));
        colName.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null || cd.getValue().getComponent() == null
                        ? "" : cd.getValue().getComponent().getName()));
        colTechSpecs.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null || cd.getValue().getComponent() == null
                        ? Labels.EMPTY
                        : Formatters.shortText(cd.getValue().getComponent().getDescription(), 70)));
        colCategory.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null || cd.getValue().getComponent() == null
                        ? Labels.EMPTY : cd.getValue().getComponent().getComponentType()));
        colQuantity.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<Number>(
                cd.getValue() == null ? 0 : cd.getValue().getTotalQuantity()));
        colMinThreshold.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<Number>(
                cd.getValue() == null ? 0 : cd.getValue().getMinThreshold()));
        colStatus.setCellValueFactory(cd -> new ReadOnlyStringWrapper(Labels.inventoryState(cd.getValue())));
        colStatus.setCellFactory(column -> new TableCell<RoomInventory, String>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                RoomInventory row = getTableRow() == null ? null : getTableRow().getItem();
                Label badge = new Label(value);
                badge.getStyleClass().addAll("badge", Labels.inventoryBadgeStyle(row));
                setGraphic(badge);
                setText(null);
            }
        });

        colActions.setCellFactory(column -> new TableCell<RoomInventory, Void>() {
            private final Button reserve = actionButton("Reserve");
            private final Button destruction = actionButton("Destruction");
            private final Button supply = actionButton("Supply");

            {
                // Οι PROFESSOR βλέπουν μόνο το απόθεμα.
                boolean manage = canManageStock();
                reserve.setDisable(!manage);
                destruction.setDisable(!manage);
                supply.setDisable(!manage);
                reserve.setOnAction(event -> withSelected(RoomInventoryController.this::reserve));
                destruction.setOnAction(event -> withSelected(RoomInventoryController.this::recordDestruction));
                supply.setOnAction(event -> withSelected(RoomInventoryController.this::requestSupply));
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : new HBox(4, reserve, destruction, supply));
            }
        });

        tblRoomInventory.setPlaceholder(new Label("Δεν βρέθηκαν καταχωρίσεις αποθέματος."));
    }

    private void configureContextMenu() {
        if (tblRoomInventory == null) {
            return;
        }
        boolean manage = canManageStock();
        MenuItem create = new MenuItem("Νέα καταχώριση αποθέματος…");
        create.setDisable(!manage);
        create.setOnAction(event -> onCreateInventory());

        MenuItem edit = new MenuItem("Επεξεργασία ποσότητας / ορίου…");
        edit.setDisable(!manage);
        edit.setOnAction(event -> onEditInventory());

        MenuItem delete = new MenuItem("Διαγραφή καταχώρισης");
        delete.setDisable(!manage);
        delete.setOnAction(event -> onDeleteInventory());

        MenuItem supply = new MenuItem("Request Supply (έλεγχος έλλειψης)");
        supply.setDisable(!manage);
        supply.setOnAction(event -> withSelected(this::requestSupply));

        MenuItem demo = new MenuItem("Demo: ταυτόχρονη δέσμευση (2 threads)…");
        demo.setDisable(!manage);
        demo.setOnAction(event -> onConcurrencyDemo());

        tblRoomInventory.setContextMenu(new ContextMenu(
                create, edit, delete,
                new SeparatorMenuItem(),
                supply,
                new SeparatorMenuItem(),
                demo));
    }

    // ------------------------------------------------------------------
    // Φόρτωση δεδομένων
    // ------------------------------------------------------------------

    private void reload() {
        Integer roomId = selectedRoomId();
        String category = selectedCategory();
        String text = txtSearch == null ? null : txtSearch.getText();
        boolean lowOnly = chkLowStockOnly != null && chkLowStockOnly.isSelected();

        try {
            Page<RoomInventory> page = inventoryService.search(
                    new InventoryFilter(roomId, category, lowOnly, text, pageIndex, PAGE_SIZE));
            totalElements = page.totalElements();
            if (page.pageIndex() != pageIndex) {
                pageIndex = page.pageIndex();
            }
            if (tblRoomInventory != null) {
                tblRoomInventory.setItems(FXCollections.observableArrayList(page.content()));
            }
            updatePagination(page);
            updateKpis(roomId);
            updateResponsible(roomId);
        } catch (RuntimeException error) {
            FxDialogs.error("Απόθεμα αίθουσας", error);
        }
    }

    private void updatePagination(Page<RoomInventory> page) {
        setText(lblShowingRange, page.rangeLabel());
        if (btnPagerPrev != null) {
            btnPagerPrev.setDisable(!page.hasPrevious());
        }
        if (btnPagerNext != null) {
            btnPagerNext.setDisable(!page.hasNext());
        }
        if (btnPageLast != null) {
            btnPageLast.setDisable(page.totalPages() <= 1);
        }
        markActive(btnPage1, page.pageIndex() == 0);
        markActive(btnPage2, page.pageIndex() == 1);
    }

    private void updateKpis(Integer roomId) {
        try {
            InventoryStats stats = inventoryService.stats(roomId);
            setText(lblComponentTypes, Formatters.number(stats.componentTypes()));
            setText(lblUnitsInRoom, Formatters.number(stats.units()));
            setText(lblLowStockItems, Formatters.number(stats.lowStock()));
            setText(lblOutOfStockItems, Formatters.number(stats.outOfStock()));
        } catch (RuntimeException error) {
            FxDialogs.error("Δείκτες αποθέματος", error);
        }
    }

    private void updateResponsible(Integer roomId) {
        if (lblRoomResponsible == null) {
            return;
        }
        if (roomId == null) {
            lblRoomResponsible.setText("Υπεύθυνος: — (όλες οι αίθουσες)");
            return;
        }
        for (Room room : rooms) {
            if (roomId.equals(room.getRoomId())) {
                String responsible = room.getResponsibleUser() == null
                        ? Labels.EMPTY : Labels.personName(room.getResponsibleUser());
                lblRoomResponsible.setText("Υπεύθυνος: " + responsible);
                return;
            }
        }
        lblRoomResponsible.setText("Υπεύθυνος: " + Labels.EMPTY);
    }

    // ------------------------------------------------------------------
    // Ενέργειες
    // ------------------------------------------------------------------

    @FXML
    private void onExportInventory() {
        if (tblRoomInventory == null || tblRoomInventory.getItems().isEmpty()) {
            FxDialogs.info("Εξαγωγή CSV", "Δεν υπάρχουν γραμμές για εξαγωγή.");
            return;
        }
        List<String> headers = List.of("Αίθουσα", "Κωδικός", "Όνομα", "Κατηγορία",
                "Ποσότητα", "Όριο", "Κατάσταση");
        List<List<String>> rows = new ArrayList<>();
        for (RoomInventory item : tblRoomInventory.getItems()) {
            rows.add(List.of(
                    safe(item.getRoom() == null ? null : item.getRoom().getRoomCode()),
                    safe(item.getComponent() == null ? null : item.getComponent().getComponentCode()),
                    safe(item.getComponent() == null ? null : item.getComponent().getName()),
                    safe(item.getComponent() == null ? null : item.getComponent().getComponentType()),
                    String.valueOf(item.getTotalQuantity() == null ? 0 : item.getTotalQuantity()),
                    String.valueOf(item.getMinThreshold() == null ? 0 : item.getMinThreshold()),
                    Labels.inventoryState(item)));
        }
        CsvExporter.export(window(), "room-inventory-" + Formatters.fileStamp() + ".csv", headers, rows);
    }

    @FXML
    private void onPreviousPage() {
        if (pageIndex > 0) {
            pageIndex--;
            reload();
        }
    }

    @FXML
    private void onNextPage() {
        if ((long) (pageIndex + 1) * PAGE_SIZE < totalElements) {
            pageIndex++;
            reload();
        }
    }

    @FXML
    private void onPage() {
        reload();
    }

    @FXML
    private void onLastPage() {
        int last = (int) Math.max(0, (totalElements - 1) / PAGE_SIZE);
        pageIndex = last;
        reload();
    }

    // ------------------------------------------------------------------
    // Reserve / Destruction / Supply
    // ------------------------------------------------------------------

    private void reserve(RoomInventory inventory) {
        if (inventory == null) {
            return;
        }
        OptionalInt units = FxDialogs.promptPositiveInt(
                "Δέσμευση αποθέματος",
                "Μονάδες προς δέσμευση από " + componentCode(inventory) + ":",
                1);
        if (units.isEmpty()) {
            return;
        }
        try {
            int remaining = inventoryService.reserve(
                    inventory.getRoom().getRoomId(), inventory.getComponent().getComponentId(), units.getAsInt());
            FxDialogs.info("Δέσμευση",
                    "Η δέσμευση ολοκληρώθηκε σε REPEATABLE_READ με PESSIMISTIC_WRITE lock.\n"
                            + "Νέο απόθεμα: " + remaining + " μονάδες.");
            reload();
        } catch (RuntimeException error) {
            FxDialogs.error("Δέσμευση", error);
        }
    }

    private void recordDestruction(RoomInventory inventory) {
        if (inventory == null) {
            return;
        }
        OptionalInt units = FxDialogs.promptPositiveInt(
                "Καταστροφή μονάδων",
                "Μονάδες προς καταστροφή από " + componentCode(inventory) + ":",
                1);
        if (units.isEmpty()) {
            return;
        }
        try {
            int remaining = inventoryService.recordDestruction(
                    inventory.getRoom().getRoomId(), inventory.getComponent().getComponentId(), units.getAsInt());
            FxDialogs.info("Καταστροφή",
                    "Η καταστροφή καταγράφηκε. Νέο απόθεμα: " + remaining + " μονάδες.");
            reload();
        } catch (RuntimeException error) {
            FxDialogs.error("Καταστροφή", error);
        }
    }

    private void requestSupply(RoomInventory inventory) {
        if (inventory == null) {
            return;
        }
        try {
            String message = inventoryService.requestSupply(
                    inventory.getRoom().getRoomId(), inventory.getComponent().getComponentId());
            FxDialogs.info("Request Supply", message);
            reload();
        } catch (RuntimeException error) {
            FxDialogs.error("Request Supply", error);
        }
    }

    // ------------------------------------------------------------------
    // CRUD αποθέματος
    // ------------------------------------------------------------------

    private void onCreateInventory() {
        List<Component> components;
        try {
            components = componentService.findAllForLookup();
        } catch (RuntimeException error) {
            FxDialogs.error("Νέα καταχώριση", error);
            return;
        }
        Optional<InventoryEditorDialog.InventoryForm> form =
                InventoryEditorDialog.show(window(), editableRooms(), components, null);
        form.ifPresent(value -> {
            try {
                inventoryService.create(value.roomId(), value.componentId(),
                        value.totalQuantity(), value.minThreshold());
                FxDialogs.info("Απόθεμα", "Η καταχώριση δημιουργήθηκε.");
                reload();
            } catch (RuntimeException error) {
                FxDialogs.error("Νέα καταχώριση", error);
            }
        });
    }

    private void onEditInventory() {
        RoomInventory selected = selected();
        if (selected == null) {
            FxDialogs.info("Απόθεμα", "Επιλέξτε πρώτα μία γραμμή αποθέματος.");
            return;
        }
        List<Component> components;
        try {
            components = componentService.findAllForLookup();
        } catch (RuntimeException error) {
            FxDialogs.error("Επεξεργασία", error);
            return;
        }
        Optional<InventoryEditorDialog.InventoryForm> form =
                InventoryEditorDialog.show(window(), editableRooms(), components, selected);
        form.ifPresent(value -> {
            try {
                inventoryService.update(value.roomId(), value.componentId(),
                        value.totalQuantity(), value.minThreshold());
                FxDialogs.info("Απόθεμα", "Η καταχώριση ενημερώθηκε.");
                reload();
            } catch (RuntimeException error) {
                FxDialogs.error("Επεξεργασία", error);
            }
        });
    }

    private void onDeleteInventory() {
        RoomInventory selected = selected();
        if (selected == null) {
            FxDialogs.info("Απόθεμα", "Επιλέξτε πρώτα μία γραμμή αποθέματος.");
            return;
        }
        String label = componentCode(selected) + " (" + selected.getRoom().getRoomCode() + ")";
        if (!FxDialogs.confirm("Διαγραφή καταχώρισης", "Να διαγραφεί το απόθεμα " + label + ";")) {
            return;
        }
        try {
            inventoryService.delete(selected.getRoom().getRoomId(),
                    selected.getComponent().getComponentId());
            FxDialogs.info("Απόθεμα", "Η καταχώριση διαγράφηκε.");
            reload();
        } catch (RuntimeException error) {
            FxDialogs.error("Διαγραφή", error);
        }
    }

    private void onConcurrencyDemo() {
        RoomInventory selected = selected();
        Integer roomId = selected == null ? selectedRoomId() : selected.getRoom().getRoomId();
        Integer componentId = selected == null ? null : selected.getComponent().getComponentId();
        ConcurrencyDemoDialog.show(window(), roomId, componentId, this::reload);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private void withSelected(java.util.function.Consumer<RoomInventory> action) {
        RoomInventory selected = selected();
        if (selected == null) {
            FxDialogs.info("Απόθεμα", "Επιλέξτε πρώτα μία γραμμή αποθέματος.");
            return;
        }
        action.accept(selected);
    }

    private RoomInventory selected() {
        return tblRoomInventory == null ? null : tblRoomInventory.getSelectionModel().getSelectedItem();
    }

    private Integer selectedRoomId() {
        if (cmbSelectRoom == null) {
            return null;
        }
        int index = cmbSelectRoom.getSelectionModel().getSelectedIndex();
        if (index <= 0 || index - 1 >= rooms.size()) {
            return null;
        }
        return rooms.get(index - 1).getRoomId();
    }

    private String selectedCategory() {
        if (cmbCategory == null) {
            return null;
        }
        int index = cmbCategory.getSelectionModel().getSelectedIndex();
        if (index <= 0) {
            return null;
        }
        String value = cmbCategory.getSelectionModel().getSelectedItem();
        return value == null || value.isBlank() ? null : value;
    }

    private void selectRoom(Integer roomId) {
        if (cmbSelectRoom == null || roomId == null) {
            return;
        }
        for (int i = 0; i < rooms.size(); i++) {
            if (roomId.equals(rooms.get(i).getRoomId())) {
                cmbSelectRoom.getSelectionModel().select(i + 1);
                pageIndex = 0;
                return;
            }
        }
    }

    private void goToPage(int index) {
        pageIndex = Math.max(0, index);
        reload();
    }

    private static String componentCode(RoomInventory inventory) {
        return inventory.getComponent() == null
                ? Labels.EMPTY : inventory.getComponent().getComponentCode();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static void setText(Label label, String value) {
        if (label != null) {
            label.setText(value);
        }
    }

    private static void markActive(Button button, boolean active) {
        if (button == null) {
            return;
        }
        button.getStyleClass().remove("active");
        if (active) {
            button.getStyleClass().add("active");
        }
    }

    private static Button actionButton(String text) {
        Button button = new Button(text);
        button.getStyleClass().add("btn-table-action");
        button.setStyle("-fx-font-size: 10px;");
        return button;
    }

    /** Μόνο ADMIN και LAB_MANAGER αλλάζουν απόθεμα. */
    private static boolean canManageStock() {
        return SessionContext.isAdmin() || SessionContext.isLabManager();
    }

    /** Ο LAB_MANAGER βλέπει/επεξεργάζεται μόνο την αίθουσα του. */
    private List<Room> editableRooms() {
        if (SessionContext.isLabManager() && SessionContext.getRoomId() != null) {
            return rooms.stream()
                    .filter(room -> SessionContext.getRoomId().equals(room.getRoomId()))
                    .toList();
        }
        return rooms;
    }

    private Window window() {
        if (containerRoomInventory != null && containerRoomInventory.getScene() != null) {
            return containerRoomInventory.getScene().getWindow();
        }
        return null;
    }

    private static void wire(Button button, Runnable action) {
        if (button != null) {
            button.setOnAction(event -> action.run());
        }
    }

    /** Χρησιμοποιείται από το Navigation (π.χ. από τον κατάλογο) — μένει δημόσιο API. */
    public void openInventoryForRoom(Integer roomId) {
        Navigation.go(NavTarget.ROOM_INVENTORY, roomId);
    }
}
