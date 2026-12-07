package com.example.compview.controllers;

import com.example.compview.dto.Availability;
import com.example.compview.dto.ComponentRow;
import com.example.compview.dto.Page;
import com.example.compview.dto.RoomStock;
import com.example.compview.model.Component;
import com.example.compview.service.ComponentService;
import com.example.compview.service.SessionContext;
import com.example.compview.ui.ComponentEditorDialog;
import com.example.compview.util.CsvExporter;
import com.example.compview.util.FxDialogs;
import com.example.compview.util.Formatters;
import com.example.compview.util.Labels;
import com.example.compview.util.NavTarget;
import com.example.compview.util.Navigation;
import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Controller του {@code ComponentCatalog.fxml} (root: {@code VBox containerComponentCatalog}).
 *
 * <p>Master κατάλογος εξαρτημάτων με δυναμική αναζήτηση (κείμενο, κατηγορία,
 * διαθεσιμότητα), detail pane με απόθεμα ανά αίθουσα και πλήρες CRUD (δεξί κλικ στον
 * πίνακα).</p>
 */
public class ComponentCatalogController {

    @FXML private VBox containerComponentCatalog;
    @FXML private HBox pnlPageHeader;
    @FXML private HBox pnlSearchRow;
    @FXML private HBox pnlFilterChips;
    @FXML private Label lblPageTitle;
    @FXML private Label lblPageSubtitle;
    @FXML private Button btnExportCatalog;
    @FXML private TextField txtCatalogSearch;
    @FXML private ComboBox<String> cmbCategoryFilter;
    @FXML private ComboBox<String> cmbAvailability;
    @FXML private Button btnChipAll;
    @FXML private Button btnChipPassive;
    @FXML private Button btnChipICs;
    @FXML private Button btnChipBoards;
    @FXML private Button btnChipDiscrete;
    @FXML private Button btnChipConnectors;
    @FXML private Button btnChipMore;
    @FXML private Label lblMasterRecords;
    @FXML private SplitPane splitCatalog;
    @FXML private VBox pnlCatalogTable;
    @FXML private TableView<ComponentRow> tblComponentCatalog;
    @FXML private TableColumn<ComponentRow, String> colCode;
    @FXML private TableColumn<ComponentRow, String> colName;
    @FXML private TableColumn<ComponentRow, String> colTechSpecs;
    @FXML private TableColumn<ComponentRow, String> colCategory;
    @FXML private TableColumn<ComponentRow, String> colPackage;
    @FXML private TableColumn<ComponentRow, Number> colLabsWithStock;
    @FXML private TableColumn<ComponentRow, Number> colTotalStock;
    @FXML private HBox pnlTableFooter;
    @FXML private Label lblShowingRange;
    @FXML private Label lblPageIndicator;
    @FXML private Button btnPrevPage;
    @FXML private Button btnNextPage;
    @FXML private VBox pnlComponentDetail;
    @FXML private VBox pnlDetailHeader;
    @FXML private Label lblDetailName;
    @FXML private Label lblDetailCode;
    @FXML private Label lblDetailCategory;
    @FXML private TextArea txtDetailDescription;
    @FXML private VBox pnlSpecifications;
    @FXML private GridPane grdSpecifications;
    @FXML private Label lblSpecResistance;
    @FXML private Label lblSpecRatedPower;
    @FXML private Label lblSpecTolerance;
    @FXML private Label lblSpecPackage;
    @FXML private Hyperlink lnkDatasheet;
    @FXML private VBox pnlStockByRoom;
    @FXML private Label lblStockTotal;
    @FXML private TableView<RoomStock> tblStockByRoom;
    @FXML private TableColumn<RoomStock, String> colRoomName;
    @FXML private TableColumn<RoomStock, Number> colQuantity;
    @FXML private TableColumn<RoomStock, Number> colThreshold;
    @FXML private Button btnOpenInRoomInventory;

    private static final int PAGE_SIZE = 10;

    private final ComponentService componentService = new ComponentService();
    private final PauseTransition searchDebounce = new PauseTransition(Duration.millis(300));

    private int pageIndex;
    private long totalElements;
    private String activeCategory;
    private ComponentRow selectedRow;

    @FXML
    private void initialize() {
        wire(btnExportCatalog, this::onExportCatalog);
        wire(btnPrevPage, this::onPreviousPage);
        wire(btnNextPage, this::onNextPage);
        wire(btnOpenInRoomInventory, this::onOpenRoomInventory);
        if (lnkDatasheet != null) {
            lnkDatasheet.setOnAction(event -> onOpenDatasheet());
        }
        configureChips();
        configureFilters();
        configureTable();
        configureContextMenu();
        reload();
    }

    // ------------------------------------------------------------------
    // Φίλτρα
    // ------------------------------------------------------------------

    private void configureChips() {
        bindChip(btnChipAll, null);
        bindChip(btnChipPassive, "PASSIVE");
        bindChip(btnChipICs, "IC");
        bindChip(btnChipBoards, "BOARD");
        bindChip(btnChipDiscrete, "DISCRETE");
        bindChip(btnChipConnectors, "CONNECTOR");
        bindChip(btnChipMore, null);
        updateChipStyles();
    }

    private void bindChip(Button chip, String category) {
        if (chip == null) {
            return;
        }
        chip.setOnAction(event -> {
            activeCategory = category;
            syncCategoryCombo(category);
            updateChipStyles();
            pageIndex = 0;
            reload();
        });
    }

    private void configureFilters() {
        List<String> categories;
        try {
            categories = componentService.findCategories();
        } catch (RuntimeException error) {
            FxDialogs.error("Κατάλογος", error);
            categories = List.of();
        }
        if (cmbCategoryFilter != null) {
            List<String> items = new ArrayList<>();
            items.add("Όλες οι κατηγορίες");
            items.addAll(categories);
            cmbCategoryFilter.setItems(FXCollections.observableArrayList(items));
            cmbCategoryFilter.getSelectionModel().selectFirst();
            cmbCategoryFilter.setOnAction(event -> {
                int index = cmbCategoryFilter.getSelectionModel().getSelectedIndex();
                activeCategory = index <= 0 ? null : cmbCategoryFilter.getSelectionModel().getSelectedItem();
                updateChipStyles();
                pageIndex = 0;
                reload();
            });
        }

        if (cmbAvailability != null) {
            List<String> options = new ArrayList<>();
            for (Availability availability : Availability.values()) {
                options.add(availability.label());
            }
            cmbAvailability.setItems(FXCollections.observableArrayList(options));
            cmbAvailability.getSelectionModel().selectFirst();
            cmbAvailability.setOnAction(event -> {
                pageIndex = 0;
                reload();
            });
        }

        if (txtCatalogSearch != null) {
            txtCatalogSearch.setOnAction(event -> {
                pageIndex = 0;
                reload();
            });
            searchDebounce.setOnFinished(event -> {
                pageIndex = 0;
                reload();
            });
            txtCatalogSearch.textProperty().addListener(
                    (observable, oldValue, newValue) -> searchDebounce.playFromStart());
        }
    }

    private void configureTable() {
        if (tblComponentCatalog == null) {
            return;
        }
        colCode.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null ? "" : cd.getValue().code()));
        colName.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null ? "" : cd.getValue().name()));
        colTechSpecs.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null ? Labels.EMPTY
                        : Formatters.shortText(cd.getValue().description(), 60)));
        colCategory.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null ? Labels.EMPTY : cd.getValue().category()));
        colPackage.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null ? Labels.EMPTY
                        : Labels.extractPackage(cd.getValue().description())));
        colLabsWithStock.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<Number>(
                cd.getValue() == null ? 0 : cd.getValue().labsWithStock()));
        colTotalStock.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<Number>(
                cd.getValue() == null ? 0 : cd.getValue().totalStock()));

        tblComponentCatalog.setPlaceholder(new Label("Δεν βρέθηκαν εξαρτήματα."));
        tblComponentCatalog.getSelectionModel().selectedItemProperty().addListener(
                (observable, oldValue, newValue) -> {
                    selectedRow = newValue;
                    onComponentSelected();
                });

        if (tblStockByRoom != null) {
            colRoomName.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null ? "" : cd.getValue().roomCode()));
            colQuantity.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<Number>(
                    cd.getValue() == null ? 0 : cd.getValue().quantity()));
            colThreshold.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<Number>(
                    cd.getValue() == null ? 0 : cd.getValue().threshold()));
            tblStockByRoom.setPlaceholder(new Label("Επιλέξτε εξάρτημα για να δείτε το απόθεμα."));
        }
    }

    private void configureContextMenu() {
        if (tblComponentCatalog == null) {
            return;
        }
        // Ο κατάλογος είναι κοινός· μόνο ο ADMIN τον αλλάζει.
        boolean canEdit = SessionContext.isAdmin();
        MenuItem create = new MenuItem("Νέο εξάρτημα…");
        create.setDisable(!canEdit);
        create.setOnAction(event -> onCreateComponent());
        MenuItem edit = new MenuItem("Επεξεργασία εξαρτήματος…");
        edit.setDisable(!canEdit);
        edit.setOnAction(event -> onEditComponent());
        MenuItem delete = new MenuItem("Διαγραφή εξαρτήματος");
        delete.setDisable(!canEdit);
        delete.setOnAction(event -> onDeleteComponent());
        tblComponentCatalog.setContextMenu(new ContextMenu(
                create, edit, new SeparatorMenuItem(), delete));
    }

    // ------------------------------------------------------------------
    // Φόρτωση
    // ------------------------------------------------------------------

    private void reload() {
        String text = txtCatalogSearch == null ? null : txtCatalogSearch.getText();
        Availability availability = selectedAvailability();
        try {
            Page<ComponentRow> page = componentService.search(text, activeCategory, availability,
                    null, pageIndex, PAGE_SIZE);
            totalElements = page.totalElements();
            if (tblComponentCatalog != null) {
                tblComponentCatalog.setItems(FXCollections.observableArrayList(page.content()));
            }
            setText(lblMasterRecords, Formatters.number(page.totalElements()) + " εγγραφές");
            setText(lblShowingRange, page.rangeLabel());
            setText(lblPageIndicator, "Σελίδα " + (page.pageIndex() + 1) + " / " + page.totalPages());
            if (btnPrevPage != null) {
                btnPrevPage.setDisable(!page.hasPrevious());
            }
            if (btnNextPage != null) {
                btnNextPage.setDisable(!page.hasNext());
            }
            if (page.isEmpty()) {
                selectedRow = null;
                clearDetail();
            }
        } catch (RuntimeException error) {
            FxDialogs.error("Κατάλογος εξαρτημάτων", error);
        }
    }

    private Availability selectedAvailability() {
        if (cmbAvailability == null) {
            return Availability.ALL;
        }
        String value = cmbAvailability.getSelectionModel().getSelectedItem();
        for (Availability availability : Availability.values()) {
            if (availability.label().equals(value)) {
                return availability;
            }
        }
        return Availability.ALL;
    }

    // ------------------------------------------------------------------
    // Detail pane
    // ------------------------------------------------------------------

    @FXML
    private void onComponentSelected() {
        if (selectedRow == null) {
            clearDetail();
            return;
        }
        Component component = selectedRow.component();
        setText(lblDetailName, component.getName());
        setText(lblDetailCode, component.getComponentCode());
        setText(lblDetailCategory, component.getComponentType());
        if (txtDetailDescription != null) {
            txtDetailDescription.setText(component.getDescription() == null ? "" : component.getDescription());
        }

        // Το schema δεν αποθηκεύει ηλεκτρικά χαρακτηριστικά - εμφανίζονται μόνο ό,τι υπάρχει.
        setText(lblSpecResistance, Labels.EMPTY);
        setText(lblSpecRatedPower, Labels.EMPTY);
        setText(lblSpecTolerance, Labels.EMPTY);
        setText(lblSpecPackage, Labels.extractPackage(component.getDescription()));

        loadStockByRoom(component.getComponentId());
    }

    private void loadStockByRoom(Integer componentId) {
        if (tblStockByRoom == null) {
            return;
        }
        try {
            List<RoomStock> stocks = componentService.findStockByComponent(componentId, null);
            tblStockByRoom.setItems(FXCollections.observableArrayList(stocks));
            long total = 0L;
            for (RoomStock stock : stocks) {
                total += stock.quantity() == null ? 0 : stock.quantity();
            }
            setText(lblStockTotal, "Σύνολο: " + Formatters.number(total) + " μονάδες σε "
                    + stocks.size() + " αίθουσες");
        } catch (RuntimeException error) {
            FxDialogs.error("Απόθεμα ανά αίθουσα", error);
        }
    }

    private void clearDetail() {
        setText(lblDetailName, "Επιλέξτε εξάρτημα");
        setText(lblDetailCode, Labels.EMPTY);
        setText(lblDetailCategory, Labels.EMPTY);
        setText(lblSpecPackage, Labels.EMPTY);
        setText(lblStockTotal, Labels.EMPTY);
        if (txtDetailDescription != null) {
            txtDetailDescription.setText("");
        }
        if (tblStockByRoom != null) {
            tblStockByRoom.setItems(FXCollections.observableArrayList());
        }
    }

    // ------------------------------------------------------------------
    // Ενέργειες
    // ------------------------------------------------------------------

    @FXML
    private void onExportCatalog() {
        if (tblComponentCatalog == null || tblComponentCatalog.getItems().isEmpty()) {
            FxDialogs.info("Εξαγωγή CSV", "Δεν υπάρχουν γραμμές για εξαγωγή.");
            return;
        }
        List<String> headers = List.of("Κωδικός", "Όνομα", "Κατηγορία",
                "Αίθουσες με απόθεμα", "Σύνολο μονάδων");
        List<List<String>> rows = new ArrayList<>();
        for (ComponentRow row : tblComponentCatalog.getItems()) {
            rows.add(List.of(
                    safe(row.code()),
                    safe(row.name()),
                    safe(row.category()),
                    String.valueOf(row.labsWithStock()),
                    String.valueOf(row.totalStock())));
        }
        CsvExporter.export(window(), "component-catalog-" + Formatters.fileStamp() + ".csv", headers, rows);
    }

    @FXML
    private void onCategoryChip() {
        reload();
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
    private void onOpenDatasheet() {
        if (selectedRow == null) {
            FxDialogs.info("Datasheet", "Επιλέξτε πρώτα ένα εξάρτημα.");
            return;
        }
        Component component = selectedRow.component();
        FxDialogs.info("Datasheet · " + component.getComponentCode(),
                (component.getDescription() == null ? "Δεν υπάρχει περιγραφή." : component.getDescription())
                        + "\n\nΤο πεδίο datasheet δεν αποθηκεύεται στο schema· "
                        + "η περιγραφή είναι η διαθέσιμη τεχνική πληροφορία.");
    }

    @FXML
    private void onOpenRoomInventory() {
        RoomStock stock = tblStockByRoom == null ? null : tblStockByRoom.getSelectionModel().getSelectedItem();
        if (stock != null) {
            Navigation.go(NavTarget.ROOM_INVENTORY, stock.roomId());
            return;
        }
        if (tblStockByRoom != null && !tblStockByRoom.getItems().isEmpty()) {
            Navigation.go(NavTarget.ROOM_INVENTORY, tblStockByRoom.getItems().get(0).roomId());
            return;
        }
        FxDialogs.info("Απόθεμα αίθουσας", "Το εξάρτημα δεν έχει απόθεμα σε καμία αίθουσα.");
    }

    // ------------------------------------------------------------------
    // CRUD
    // ------------------------------------------------------------------

    private void onCreateComponent() {
        Optional<ComponentEditorDialog.ComponentForm> form =
                ComponentEditorDialog.show(window(), null);
        form.ifPresent(value -> {
            try {
                componentService.create(value.code(), value.name(), value.description(), value.type());
                FxDialogs.info("Εξάρτημα", "Το εξάρτημα δημιουργήθηκε.");
                pageIndex = 0;
                reload();
            } catch (RuntimeException error) {
                FxDialogs.error("Νέο εξάρτημα", error);
            }
        });
    }

    private void onEditComponent() {
        if (selectedRow == null) {
            FxDialogs.info("Εξάρτημα", "Επιλέξτε πρώτα ένα εξάρτημα.");
            return;
        }
        Component existing = selectedRow.component();
        Optional<ComponentEditorDialog.ComponentForm> form =
                ComponentEditorDialog.show(window(), existing);
        form.ifPresent(value -> {
            try {
                componentService.update(existing.getComponentId(), value.code(), value.name(),
                        value.description(), value.type());
                FxDialogs.info("Εξάρτημα", "Οι αλλαγές αποθηκεύτηκαν.");
                reload();
            } catch (RuntimeException error) {
                FxDialogs.error("Επεξεργασία εξαρτήματος", error);
            }
        });
    }

    private void onDeleteComponent() {
        if (selectedRow == null) {
            FxDialogs.info("Εξάρτημα", "Επιλέξτε πρώτα ένα εξάρτημα.");
            return;
        }
        Component existing = selectedRow.component();
        if (!FxDialogs.confirm("Διαγραφή εξαρτήματος",
                "Να διαγραφεί το " + existing.getComponentCode() + " — " + existing.getName() + ";")) {
            return;
        }
        try {
            componentService.delete(existing.getComponentId());
            FxDialogs.info("Εξάρτημα", "Το εξάρτημα διαγράφηκε.");
            selectedRow = null;
            clearDetail();
            reload();
        } catch (RuntimeException error) {
            FxDialogs.error("Διαγραφή εξαρτήματος", error);
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private void syncCategoryCombo(String category) {
        if (cmbCategoryFilter == null) {
            return;
        }
        if (category == null) {
            cmbCategoryFilter.getSelectionModel().selectFirst();
            return;
        }
        List<String> items = cmbCategoryFilter.getItems();
        for (int i = 0; i < items.size(); i++) {
            if (category.equals(items.get(i))) {
                cmbCategoryFilter.getSelectionModel().select(i);
                return;
            }
        }
    }

    private void updateChipStyles() {
        Button[] chips = {btnChipAll, btnChipPassive, btnChipICs, btnChipBoards,
                btnChipDiscrete, btnChipConnectors, btnChipMore};
        String[] categories = {null, "PASSIVE", "IC", "BOARD", "DISCRETE", "CONNECTOR", null};
        for (int i = 0; i < chips.length; i++) {
            if (chips[i] == null) {
                continue;
            }
            chips[i].getStyleClass().remove("active");
            boolean active = categories[i] == null
                    ? activeCategory == null && chips[i] == btnChipAll
                    : categories[i].equals(activeCategory);
            if (active) {
                chips[i].getStyleClass().add("active");
            }
        }
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static void setText(Label label, String value) {
        if (label != null) {
            label.setText(value);
        }
    }

    private Window window() {
        if (containerComponentCatalog != null && containerComponentCatalog.getScene() != null) {
            return containerComponentCatalog.getScene().getWindow();
        }
        return null;
    }

    private static void wire(Button button, Runnable action) {
        if (button != null) {
            button.setOnAction(event -> action.run());
        }
    }
}
