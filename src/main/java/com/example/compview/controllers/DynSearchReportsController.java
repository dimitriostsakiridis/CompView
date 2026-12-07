package com.example.compview.controllers;

import com.example.compview.dto.CustomQueryResult;
import com.example.compview.dto.DestructionStat;
import com.example.compview.dto.Page;
import com.example.compview.dto.RequestStatusCount;
import com.example.compview.dto.SearchAnalytics;
import com.example.compview.dto.SearchCriteria;
import com.example.compview.model.ActionType;
import com.example.compview.model.Department;
import com.example.compview.model.RequestStatus;
import com.example.compview.model.Room;
import com.example.compview.model.RoomInventory;
import com.example.compview.service.ComponentService;
import com.example.compview.service.RoomService;
import com.example.compview.service.SearchService;
import com.example.compview.service.SessionContext;
import com.example.compview.util.CsvExporter;
import com.example.compview.util.FxDialogs;
import com.example.compview.util.Formatters;
import com.example.compview.util.Labels;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.prefs.Preferences;

/**
 * Controller του {@code DynSearchReports.fxml}.
 *
 * <p>Δυναμικά φίλτρα (ημερομηνίες, αίθουσα, κατηγορία, τύπος ενέργειας, κατάσταση) που
 * τροφοδοτούν τις HQL αναζητήσεις του {@link SearchService}, με κάρτες analytics και
 * εξαγωγή CSV.</p>
 */
public class DynSearchReportsController {

    @FXML private VBox containerDynSearch;
    @FXML private HBox pnlPageHeader;
    @FXML private HBox pnlWorkspace;
    @FXML private Label lblPageTitle;
    @FXML private Label lblPageSubtitle;
    @FXML private Button btnSaveQuery;
    @FXML private VBox pnlFilterBuilder;
    @FXML private VBox pnlFilterHeader;
    @FXML private VBox pnlFilterBody;
    @FXML private DatePicker dpFrom;
    @FXML private DatePicker dpTo;
    @FXML private ComboBox<String> cmbSearchRoom;
    @FXML private ComboBox<String> cmbSearchCategory;
    @FXML private ComboBox<String> cmbSearchAction;
    @FXML private ComboBox<String> cmbSearchStatus;
    @FXML private Button btnExecuteSearch;
    @FXML private Button btnResetFilters;
    @FXML private VBox pnlResultsColumn;
    @FXML private HBox pnlAnalyticsRow;
    @FXML private VBox pnlTransfersCard;
    @FXML private VBox pnlDestructionCard;
    @FXML private VBox pnlApprovedCard;
    @FXML private Label lblTotalTransfers;
    @FXML private Label lblDestructionValue;
    @FXML private Label lblApprovedMovements;
    @FXML private VBox pnlQueryResults;
    @FXML private HBox pnlResultsHeader;
    @FXML private HBox pnlResultsMeta;
    @FXML private HBox pnlResultsFooter;
    @FXML private Label lblResultsSubtitle;
    @FXML private Label lblAppliedFilters;
    @FXML private Label lblSortOrder;
    @FXML private Label lblShowingRange;
    @FXML private Label lblPageIndicator;
    @FXML private Button btnExportCSV;
    @FXML private Button btnPrevPage;
    @FXML private Button btnNextPage;
    @FXML private TableView<CustomQueryResult> tblSearchResults;
    @FXML private TableColumn<CustomQueryResult, String> colRecordId;
    @FXML private TableColumn<CustomQueryResult, String> colComponentCode;
    @FXML private TableColumn<CustomQueryResult, String> colActionType;
    @FXML private TableColumn<CustomQueryResult, String> colRoomRoute;
    @FXML private TableColumn<CustomQueryResult, String> colStatus;
    @FXML private TableColumn<CustomQueryResult, LocalDate> colDate;
    @FXML private TableColumn<CustomQueryResult, Number> colQuantity;

    private static final int PAGE_SIZE = SearchCriteria.PAGE_SIZE;

    private final SearchService searchService = new SearchService();
    private final RoomService roomService = new RoomService();
    private final ComponentService componentService = new ComponentService();

    private List<Room> rooms = List.of();
    private int pageIndex;
    private long totalElements;

    @FXML
    private void initialize() {
        wire(btnSaveQuery, this::onSaveQuery);
        wire(btnExecuteSearch, this::onExecuteSearch);
        wire(btnResetFilters, this::onResetFilters);
        wire(btnExportCSV, this::onExportCsv);
        wire(btnPrevPage, this::onPreviousPage);
        wire(btnNextPage, this::onNextPage);

        configureFilters();
        configureTable();
        configureReports();
        setText(lblSortOrder, "Ταξινόμηση: νεότερα πρώτα (report_id desc)");
        onExecuteSearch();
    }

    // ------------------------------------------------------------------
    // Φίλτρα
    // ------------------------------------------------------------------

    private void configureFilters() {
        try {
            rooms = roomService.findAll();
        } catch (RuntimeException error) {
            FxDialogs.error("Αναζήτηση", error);
            rooms = List.of();
        }

        if (cmbSearchRoom != null) {
            List<String> labels = new ArrayList<>();
            labels.add("Όλες οι αίθουσες");
            for (Room room : rooms) {
                labels.add(room.getRoomCode() + " — " + (room.getName() == null ? "" : room.getName()));
            }
            cmbSearchRoom.setItems(FXCollections.observableArrayList(labels));
            cmbSearchRoom.getSelectionModel().selectFirst();
            cmbSearchRoom.setOnAction(event -> onExecuteSearch());
            // Ο LAB_MANAGER βλέπει μόνο την αίθουσα του.
            if (SessionContext.isLabManager() && SessionContext.getRoomId() != null) {
                selectRoom(cmbSearchRoom, SessionContext.getRoomId());
                cmbSearchRoom.setDisable(true);
            }
        }

        if (cmbSearchCategory != null) {
            List<String> labels = new ArrayList<>();
            labels.add("Όλες οι κατηγορίες");
            try {
                labels.addAll(componentService.findCategories());
            } catch (RuntimeException error) {
                FxDialogs.error("Κατηγορίες", error);
            }
            cmbSearchCategory.setItems(FXCollections.observableArrayList(labels));
            cmbSearchCategory.getSelectionModel().selectFirst();
            cmbSearchCategory.setOnAction(event -> onExecuteSearch());
        }

        if (cmbSearchAction != null) {
            List<String> labels = new ArrayList<>();
            labels.add("Όλοι οι τύποι");
            labels.addAll(Labels.actionTypes());
            cmbSearchAction.setItems(FXCollections.observableArrayList(labels));
            cmbSearchAction.getSelectionModel().selectFirst();
            cmbSearchAction.setOnAction(event -> onExecuteSearch());
        }

        if (cmbSearchStatus != null) {
            List<String> labels = new ArrayList<>();
            labels.add("Όλες οι καταστάσεις");
            labels.addAll(Labels.statuses());
            cmbSearchStatus.setItems(FXCollections.observableArrayList(labels));
            cmbSearchStatus.getSelectionModel().selectFirst();
            cmbSearchStatus.setOnAction(event -> onExecuteSearch());
        }

        if (dpFrom != null) {
            dpFrom.setOnAction(event -> onExecuteSearch());
        }
        if (dpTo != null) {
            dpTo.setOnAction(event -> onExecuteSearch());
        }
    }

    private void configureTable() {
        if (tblSearchResults == null) {
            return;
        }
        colRecordId.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null ? "" : cd.getValue().recordId()));
        colComponentCode.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null ? "" : cd.getValue().componentCode()));
        colActionType.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null ? Labels.EMPTY : Labels.action(cd.getValue().actionType())));
        colRoomRoute.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null ? Labels.EMPTY : cd.getValue().roomRoute()));
        colStatus.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null ? "" : Labels.status(cd.getValue().status())));
        colDate.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(
                cd.getValue() == null ? null : cd.getValue().date()));
        colDate.setCellFactory(column -> new TableCell<CustomQueryResult, LocalDate>() {
            @Override
            protected void updateItem(LocalDate value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : Formatters.date(value));
            }
        });
        colQuantity.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<Number>(
                cd.getValue() == null ? 0 : cd.getValue().quantity()));
        tblSearchResults.setPlaceholder(new Label("Δεν βρέθηκαν αποτελέσματα για τα φίλτρα."));
    }

    // ------------------------------------------------------------------
    // Εκτέλεση αναζήτησης
    // ------------------------------------------------------------------

    @FXML
    private void onExecuteSearch() {
        SearchCriteria criteria = currentCriteria();
        try {
            Page<CustomQueryResult> page = searchService.searchMovements(criteria);
            SearchAnalytics analytics = searchService.analytics(criteria);

            totalElements = page.totalElements();
            if (tblSearchResults != null) {
                tblSearchResults.setItems(FXCollections.observableArrayList(page.content()));
            }
            setText(lblTotalTransfers, Formatters.number(analytics.transfers()));
            setText(lblDestructionValue, Formatters.number(analytics.destructionUnits()));
            setText(lblApprovedMovements, Formatters.number(analytics.approvedRequests()));

            setText(lblResultsSubtitle, "Αποτελέσματα: " + Formatters.number(page.totalElements()) + " αιτήσεις");
            setText(lblAppliedFilters, describeFilters(criteria));
            setText(lblShowingRange, page.rangeLabel());
            setText(lblPageIndicator, "Σελίδα " + (page.pageIndex() + 1) + " / " + page.totalPages());
            if (btnPrevPage != null) {
                btnPrevPage.setDisable(!page.hasPrevious());
            }
            if (btnNextPage != null) {
                btnNextPage.setDisable(!page.hasNext());
            }
        } catch (RuntimeException error) {
            FxDialogs.error("Δυναμική αναζήτηση", error);
        }
    }

    @FXML
    private void onResetFilters() {
        if (dpFrom != null) {
            dpFrom.setValue(null);
        }
        if (dpTo != null) {
            dpTo.setValue(null);
        }
        if (SessionContext.isLabManager() && SessionContext.getRoomId() != null) {
            selectRoom(cmbSearchRoom, SessionContext.getRoomId());
        } else {
            selectFirst(cmbSearchRoom);
        }
        selectFirst(cmbSearchCategory);
        selectFirst(cmbSearchAction);
        selectFirst(cmbSearchStatus);
        pageIndex = 0;
        onExecuteSearch();
    }

    @FXML
    private void onSaveQuery() {
        SearchCriteria criteria = currentCriteria();
        Optional<String> name = FxDialogs.prompt("Αποθήκευση ερωτήματος",
                "Όνομα ερωτήματος:", "query-" + Formatters.fileStamp());
        if (name.isEmpty() || name.get().isBlank()) {
            return;
        }
        try {
            Preferences preferences = Preferences.userNodeForPackage(DynSearchReportsController.class);
            preferences.put("saved." + name.get().strip(), serialize(criteria));
            preferences.flush();
            FxDialogs.info("Αποθήκευση", "Το ερώτημα «" + name.get().strip() + "» αποθηκεύτηκε τοπικά.");
        } catch (RuntimeException | java.util.prefs.BackingStoreException error) {
            FxDialogs.error("Αποθήκευση", "Δεν ήταν δυνατή η αποθήκευση του ερωτήματος.");
        }
    }

    @FXML
    private void onExportCsv() {
        if (tblSearchResults == null || tblSearchResults.getItems().isEmpty()) {
            FxDialogs.info("Εξαγωγή CSV", "Δεν υπάρχουν αποτελέσματα για εξαγωγή.");
            return;
        }
        List<String> headers = List.of("Αίτημα", "Εξαρτήματα", "Τύπος",
                "Διαδρομή", "Κατάσταση", "Ημερομηνία", "Μονάδες");
        List<List<String>> rows = new ArrayList<>();
        for (CustomQueryResult result : tblSearchResults.getItems()) {
            rows.add(List.of(
                    safe(result.recordId()),
                    safe(result.componentCode()),
                    Labels.action(result.actionType()),
                    safe(result.roomRoute()),
                    Labels.status(result.status()),
                    Formatters.date(result.date()),
                    String.valueOf(result.quantity() == null ? 0 : result.quantity())));
        }
        CsvExporter.export(window(), "dynamic-search-" + Formatters.fileStamp() + ".csv", headers, rows);
    }

    @FXML
    private void onPreviousPage() {
        if (pageIndex > 0) {
            pageIndex--;
            onExecuteSearch();
        }
    }

    @FXML
    private void onNextPage() {
        if ((long) (pageIndex + 1) * PAGE_SIZE < totalElements) {
            pageIndex++;
            onExecuteSearch();
        }
    }

    // ------------------------------------------------------------------
    // Αναφορές των δυναμικών queries (#2 - #5)
    // ------------------------------------------------------------------

    private void configureReports() {
        if (tblSearchResults != null) {
            MenuItem transfers = new MenuItem("Μεταφορές μεταξύ αιθουσών (INTER_ROOM_SUPPLY)…");
            transfers.setOnAction(event -> showTransfersReport());
            MenuItem destructions = new MenuItem("Καταστροφές ανά αίθουσα / ημερομηνία…");
            destructions.setOnAction(event -> showDestructionReport());
            MenuItem tracking = new MenuItem("Παρακολούθηση ανά κατάσταση / υπεύθυνο…");
            tracking.setOnAction(event -> showTrackingReport());
            MenuItem shortages = new MenuItem("Ελλείψεις κάτω από το minThreshold…");
            shortages.setOnAction(event -> showShortageReport());

            tblSearchResults.setContextMenu(new ContextMenu(
                    transfers, destructions, tracking, new SeparatorMenuItem(), shortages));
        }
        if (pnlTransfersCard != null) {
            pnlTransfersCard.setOnMouseClicked(event -> showTransfersReport());
        }
        if (pnlDestructionCard != null) {
            pnlDestructionCard.setOnMouseClicked(event -> showDestructionReport());
        }
        if (pnlApprovedCard != null) {
            pnlApprovedCard.setOnMouseClicked(event -> showTrackingReport());
        }
    }

    private void showTransfersReport() {
        try {
            List<CustomQueryResult> rows = searchService.findInterRoomTransfers(currentCriteria());
            StringBuilder text = new StringBuilder(
                    "Ιστορικό INTER_ROOM_SUPPLY (μεταφορές μεταξύ αιθουσών)\n\n");
            if (rows.isEmpty()) {
                text.append("Καμία μεταφορά για τα τρέχοντα φίλτρα.");
            }
            for (CustomQueryResult row : rows) {
                text.append(row.recordId()).append("   ")
                        .append(row.roomRoute()).append("   ")
                        .append(Formatters.date(row.date())).append("   ")
                        .append(row.quantity()).append(" μονάδες   ")
                        .append(Labels.status(row.status())).append('\n');
            }
            showReport("Μεταφορές μεταξύ αιθουσών", text.toString());
        } catch (RuntimeException error) {
            FxDialogs.error("Αναφορά μεταφορών", error);
        }
    }

    private void showDestructionReport() {
        try {
            List<DestructionStat> rows = searchService.destructionByRoomAndDate(currentCriteria());
            StringBuilder text = new StringBuilder(
                    "Καταστροφές (DESTRUCTION) ανά αίθουσα και ημερομηνία\n\n");
            if (rows.isEmpty()) {
                text.append("Καμία καταστροφή για τα τρέχοντα φίλτρα.");
            }
            long totalUnits = 0L;
            for (DestructionStat row : rows) {
                text.append(row.roomCode()).append("   ")
                        .append(Formatters.date(row.date())).append("   ")
                        .append(Formatters.number(row.units())).append(" μονάδες   ")
                        .append(row.requests()).append(" αιτήσεις\n");
                totalUnits += row.units();
            }
            if (!rows.isEmpty()) {
                text.append("\nΣύνολο: ").append(Formatters.number(totalUnits)).append(" μονάδες σε ")
                        .append(rows.size()).append(" ομάδες.");
            }
            showReport("Καταστροφές ανά αίθουσα/ημερομηνία", text.toString());
        } catch (RuntimeException error) {
            FxDialogs.error("Αναφορά καταστροφών", error);
        }
    }

    private void showTrackingReport() {
        try {
            List<RequestStatusCount> rows = searchService.trackRequests(currentCriteria());
            StringBuilder text = new StringBuilder(
                    "Παρακολούθηση αιτήσεων ανά κατάσταση και υπεύθυνο\n\n");
            if (rows.isEmpty()) {
                text.append("Καμία αίτηση για τα τρέχοντα φίλτρα.");
            }
            for (RequestStatusCount row : rows) {
                text.append(Labels.status(row.status())).append("   ")
                        .append(row.responsible()).append("   ")
                        .append(row.requests()).append(" αιτήσεις   ")
                        .append(Formatters.number(row.units())).append(" μονάδες\n");
            }
            showReport("Παρακολούθηση αιτήσεων", text.toString());
        } catch (RuntimeException error) {
            FxDialogs.error("Αναφορά παρακολούθησης", error);
        }
    }

    private void showShortageReport() {
        try {
            Department department = roomService.findPrimaryDepartment();
            Integer departmentId = department == null ? null : department.getDepartmentId();
            List<RoomInventory> rows = searchService.shortageBelowThreshold(departmentId);
            StringBuilder text = new StringBuilder("Ελλείψεις κάτω από το minThreshold (όλο το τμήμα)\n\n");
            if (rows.isEmpty()) {
                text.append("Κανένα εξάρτημα κάτω από το όριο.");
            }
            for (RoomInventory row : rows) {
                text.append(row.getRoom() == null ? Labels.EMPTY : row.getRoom().getRoomCode())
                        .append("   ")
                        .append(row.getComponent() == null ? Labels.EMPTY
                                : row.getComponent().getComponentCode() + " — " + row.getComponent().getName())
                        .append("   απόθεμα ").append(row.getTotalQuantity())
                        .append(" / όριο ").append(row.getMinThreshold())
                        .append(row.isBelowThreshold() ? "   ⚠ έλλειψη" : "")
                        .append('\n');
            }
            showReport("Ελλείψεις τμήματος", text.toString());
        } catch (RuntimeException error) {
            FxDialogs.error("Αναφορά ελλείψεων", error);
        }
    }

    private void showReport(String title, String content) {
        Dialog<ButtonType> dialog = new Dialog<>();
        Window owner = window();
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setTitle("CompView · " + title);
        dialog.setHeaderText(title);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        TextArea area = new TextArea(content);
        area.setEditable(false);
        area.setWrapText(false);
        area.setPrefRowCount(18);
        area.setPrefColumnCount(78);
        dialog.getDialogPane().setContent(area);
        dialog.showAndWait();
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private SearchCriteria currentCriteria() {
        LocalDate from = dpFrom == null ? null : dpFrom.getValue();
        LocalDate to = dpTo == null ? null : dpTo.getValue();
        return new SearchCriteria(from, to, selectedRoomId(), selectedCategory(),
                selectedAction(), selectedStatus(), null, pageIndex, PAGE_SIZE);
    }

    private void selectRoom(ComboBox<String> combo, Integer roomId) {
        if (combo == null || roomId == null) {
            return;
        }
        for (int i = 0; i < rooms.size(); i++) {
            if (roomId.equals(rooms.get(i).getRoomId())) {
                combo.getSelectionModel().select(i + 1);
                return;
            }
        }
    }

    private Integer selectedRoomId() {
        if (cmbSearchRoom == null) {
            return null;
        }
        int index = cmbSearchRoom.getSelectionModel().getSelectedIndex();
        if (index <= 0 || index - 1 >= rooms.size()) {
            return null;
        }
        // Το combo έχει πρώτο item «Όλες οι αίθουσες», άρα index-1 → rooms.
        return rooms.get(index - 1).getRoomId();
    }

    private String selectedCategory() {
        if (cmbSearchCategory == null) {
            return null;
        }
        int index = cmbSearchCategory.getSelectionModel().getSelectedIndex();
        return index <= 0 ? null : cmbSearchCategory.getSelectionModel().getSelectedItem();
    }

    private ActionType selectedAction() {
        if (cmbSearchAction == null) {
            return null;
        }
        int index = cmbSearchAction.getSelectionModel().getSelectedIndex();
        if (index <= 0) {
            return null;
        }
        return Labels.actionOf(cmbSearchAction.getSelectionModel().getSelectedItem());
    }

    private RequestStatus selectedStatus() {
        if (cmbSearchStatus == null) {
            return null;
        }
        int index = cmbSearchStatus.getSelectionModel().getSelectedIndex();
        if (index <= 0) {
            return null;
        }
        return Labels.statusOf(cmbSearchStatus.getSelectionModel().getSelectedItem());
    }

    private String describeFilters(SearchCriteria criteria) {
        List<String> parts = new ArrayList<>();
        if (criteria.from() != null) {
            parts.add("Από " + Formatters.date(criteria.from()));
        }
        if (criteria.to() != null) {
            parts.add("Έως " + Formatters.date(criteria.to()));
        }
        if (criteria.roomId() != null) {
            parts.add("Αίθουσα: " + cmbSearchRoom.getSelectionModel().getSelectedItem());
        }
        if (criteria.category() != null) {
            parts.add("Κατηγορία: " + criteria.category());
        }
        if (criteria.action() != null) {
            parts.add("Τύπος: " + Labels.action(criteria.action()));
        }
        if (criteria.status() != null) {
            parts.add("Κατάσταση: " + Labels.status(criteria.status()));
        }
        return parts.isEmpty() ? "Χωρίς φίλτρα (όλο το ιστορικό)" : String.join(" · ", parts);
    }

    private String serialize(SearchCriteria criteria) {
        return "from=" + (criteria.from() == null ? "" : criteria.from())
                + ";to=" + (criteria.to() == null ? "" : criteria.to())
                + ";roomId=" + (criteria.roomId() == null ? "" : criteria.roomId())
                + ";category=" + (criteria.category() == null ? "" : criteria.category())
                + ";action=" + (criteria.action() == null ? "" : criteria.action())
                + ";status=" + (criteria.status() == null ? "" : criteria.status());
    }

    private static void selectFirst(ComboBox<String> combo) {
        if (combo != null && !combo.getItems().isEmpty()) {
            combo.getSelectionModel().selectFirst();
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

    private javafx.stage.Window window() {
        if (containerDynSearch != null && containerDynSearch.getScene() != null) {
            return containerDynSearch.getScene().getWindow();
        }
        return null;
    }

    private static void wire(Button button, Runnable action) {
        if (button != null) {
            button.setOnAction(event -> action.run());
        }
    }
}
