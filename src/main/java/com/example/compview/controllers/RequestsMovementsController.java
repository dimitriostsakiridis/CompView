package com.example.compview.controllers;

import com.example.compview.dto.Page;
import com.example.compview.dto.RequestFilter;
import com.example.compview.dto.RequestTabCounts;
import com.example.compview.model.ActionType;
import com.example.compview.model.ReportRequest;
import com.example.compview.model.RequestItem;
import com.example.compview.model.RequestStatus;
import com.example.compview.service.InventoryService;
import com.example.compview.service.RequestService;
import com.example.compview.service.SessionContext;
import com.example.compview.util.CsvExporter;
import com.example.compview.util.FxDialogs;
import com.example.compview.util.Formatters;
import com.example.compview.util.Labels;
import com.example.compview.util.PayloadAware;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Controller του {@code RequestsMovements.fxml}.
 *
 * <p>Tabs (όλα / εισερχόμενα / απεσταλμένα / ελλείψεις), φίλτρο κατάστασης, λίστα με
 * pagination, detail pane με τις γραμμές της αίτησης και ενέργειες
 * <b>Approve</b> ({@code CALL process_request_approval}) / <b>Reject</b>.</p>
 */
public class RequestsMovementsController implements PayloadAware {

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
    @FXML private TableView<ReportRequest> tblRequests;
    @FXML private TableColumn<ReportRequest, String> colReqId;
    @FXML private TableColumn<ReportRequest, String> colActionType;
    @FXML private TableColumn<ReportRequest, String> colRequester;
    @FXML private TableColumn<ReportRequest, String> colRecipient;
    @FXML private TableColumn<ReportRequest, String> colSourceRoom;
    @FXML private TableColumn<ReportRequest, String> colTargetRoom;
    @FXML private TableColumn<ReportRequest, LocalDateTime> colCreatedAt;
    @FXML private TableColumn<ReportRequest, String> colStatus;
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
    @FXML private TableView<RequestItem> tblRequestItems;
    @FXML private TableColumn<RequestItem, String> colItemCode;
    @FXML private TableColumn<RequestItem, String> colItemName;
    @FXML private TableColumn<RequestItem, Number> colReqQuantity;
    @FXML private TableColumn<RequestItem, Number> colAvailableStock;
    @FXML private Label lblReviewerRole;
    @FXML private Label lblReviewNote;
    @FXML private Button btnReject;
    @FXML private Button btnApprove;

    private static final int PAGE_SIZE = RequestFilter.PAGE_SIZE;

    private enum Tab {
        ALL, INCOMING, SENT, SHORTAGE
    }

    private final RequestService requestService = new RequestService();
    private final InventoryService inventoryService = new InventoryService();

    private Tab activeTab = Tab.ALL;
    private int pageIndex;
    private long totalElements;
    private ReportRequest selectedRequest;
    private java.util.Map<Integer, Integer> availableByComponent = java.util.Map.of();

    @FXML
    private void initialize() {
        wire(btnNewRequest, this::onNewRequest);
        wire(btnTabAll, () -> selectTab(Tab.ALL));
        wire(btnTabIncoming, () -> selectTab(Tab.INCOMING));
        wire(btnTabSent, () -> selectTab(Tab.SENT));
        wire(btnTabShortage, () -> selectTab(Tab.SHORTAGE));
        wire(btnExportRequests, this::onExportRequests);
        wire(btnPrevPage, this::onPreviousPage);
        wire(btnNextPage, this::onNextPage);
        wire(btnReject, this::onRejectRequest);
        wire(btnApprove, this::onApproveRequest);

        configureFilters();
        configureTables();
        updateTabStyles();
        reload();
    }

    // ------------------------------------------------------------------
    // Payload: άνοιγμα συγκεκριμένης αίτησης
    // ------------------------------------------------------------------

    @Override
    public void onPayload(Object payload) {
        if (!(payload instanceof Integer reportId)) {
            return;
        }
        activeTab = Tab.ALL;
        if (cmbStatusFilter != null) {
            cmbStatusFilter.getSelectionModel().selectFirst();
        }
        updateTabStyles();
        pageIndex = 0;
        reload();

        ReportRequest request = requestService.findDetail(reportId);
        if (request != null) {
            showDetail(request);
            if (tblRequests != null) {
                for (ReportRequest row : tblRequests.getItems()) {
                    if (reportId.equals(row.getReportId())) {
                        tblRequests.getSelectionModel().select(row);
                        break;
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Φόρτωση
    // ------------------------------------------------------------------

    private void configureFilters() {
        if (cmbStatusFilter != null) {
            List<String> options = new ArrayList<>();
            options.add("Όλες οι καταστάσεις");
            options.addAll(Labels.statuses());
            cmbStatusFilter.setItems(FXCollections.observableArrayList(options));
            cmbStatusFilter.getSelectionModel().selectFirst();
            cmbStatusFilter.setOnAction(event -> {
                pageIndex = 0;
                reload();
            });
        }
    }

    private void configureTables() {
        if (tblRequests != null) {
            colReqId.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null ? "" : "#" + cd.getValue().getReportId()));
            colActionType.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null ? Labels.EMPTY : Labels.action(cd.getValue().getActionType())));
            colRequester.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null ? Labels.EMPTY : Labels.personName(cd.getValue().getRequester())));
            colRecipient.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null ? Labels.EMPTY : Labels.personName(cd.getValue().getRecipient())));
            colSourceRoom.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null || cd.getValue().getSourceRoom() == null
                            ? Labels.EMPTY : cd.getValue().getSourceRoom().getRoomCode()));
            colTargetRoom.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null || cd.getValue().getTargetRoom() == null
                            ? Labels.EMPTY : cd.getValue().getTargetRoom().getRoomCode()));
            colCreatedAt.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(
                    cd.getValue() == null ? null : cd.getValue().getCreatedAt()));
            colCreatedAt.setCellFactory(column -> new TableCell<ReportRequest, LocalDateTime>() {
                @Override
                protected void updateItem(LocalDateTime value, boolean empty) {
                    super.updateItem(value, empty);
                    setText(empty ? null : Formatters.dateTime(value));
                }
            });
            colStatus.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null ? "" : Labels.status(cd.getValue().getStatus())));
            colStatus.setCellFactory(column -> new TableCell<ReportRequest, String>() {
                @Override
                protected void updateItem(String value, boolean empty) {
                    super.updateItem(value, empty);
                    if (empty || value == null) {
                        setText(null);
                        setGraphic(null);
                        return;
                    }
                    ReportRequest row = getTableRow() == null ? null : getTableRow().getItem();
                    Label badge = new Label(value);
                    badge.getStyleClass().addAll("badge",
                            row == null ? "badge-neutral" : Labels.statusBadgeStyle(row.getStatus()));
                    setGraphic(badge);
                    setText(null);
                }
            });

            tblRequests.setPlaceholder(new Label("Δεν υπάρχουν αιτήσεις για αυτό το φίλτρο."));
            tblRequests.getSelectionModel().selectedItemProperty().addListener(
                    (observable, oldValue, newValue) -> showDetail(newValue));
        }

        if (tblRequestItems != null) {
            colItemCode.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null || cd.getValue().getComponent() == null
                            ? "" : cd.getValue().getComponent().getComponentCode()));
            colItemName.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                    cd.getValue() == null || cd.getValue().getComponent() == null
                            ? "" : cd.getValue().getComponent().getName()));
            colReqQuantity.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<Number>(
                    cd.getValue() == null ? 0 : cd.getValue().getQuantity()));
            colAvailableStock.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<Number>(
                    availableStock(cd.getValue())));            tblRequestItems.setPlaceholder(new Label("Επιλέξτε αίτηση."));
        }
    }

    private void reload() {
        RequestStatus status = selectedStatus();
        // Ο καθηγητής και ο LAB_MANAGER βλέπουν μόνο αιτήσεις της αίθουσας τους.
        Integer ownRoomId = SessionContext.getRoomId();
        Integer roomScope = null;
        if (ownRoomId != null) {
            if (SessionContext.isLabManager() && (activeTab == Tab.ALL || activeTab == Tab.SHORTAGE)) {
                roomScope = ownRoomId;
            } else if (SessionContext.isProfessor()
                    && (activeTab == Tab.ALL || activeTab == Tab.SHORTAGE)) {
                roomScope = ownRoomId;
            }
        }
        RequestFilter filter = new RequestFilter(
                activeTab == Tab.SENT ? SessionContext.getUserId() : null,
                activeTab == Tab.INCOMING ? SessionContext.getUserId() : null,
                activeTab == Tab.SHORTAGE,
                status,
                null,
                roomScope,
                pageIndex,
                PAGE_SIZE);
        try {
            Page<ReportRequest> page = requestService.search(filter);
            totalElements = page.totalElements();
            if (tblRequests != null) {
                tblRequests.setItems(FXCollections.observableArrayList(page.content()));
                tblRequests.getSelectionModel().clearSelection();
            }
            selectedRequest = null;
            clearDetail();

            setText(lblRequestCount, Formatters.number(page.totalElements()) + " αιτήσεις");
            setText(lblShowingRange, page.rangeLabel());
            setText(lblPageIndicator, "Σελίδα " + (page.pageIndex() + 1) + " / " + page.totalPages());
            setText(lblScopePeriod, describeScope());
            // Τα νούμερα των tabs ξαναϋπολογίζονται μαζί με τη λίστα.
            refreshTabCounts();
            if (btnPrevPage != null) {
                btnPrevPage.setDisable(!page.hasPrevious());
            }
            if (btnNextPage != null) {
                btnNextPage.setDisable(!page.hasNext());
            }
        } catch (RuntimeException error) {
            FxDialogs.error("Αιτήσεις", error);
        }
    }

    private void showDetail(ReportRequest request) {
        selectedRequest = request;
        boolean hasSelection = request != null;
        boolean reviewAllowed = hasSelection && canReview(request);
        if (btnApprove != null) {
            btnApprove.setDisable(!hasSelection || request.getStatus() != RequestStatus.PENDING
                    || !reviewAllowed);
        }
        if (btnReject != null) {
            btnReject.setDisable(!hasSelection || request.getStatus() != RequestStatus.PENDING
                    || !reviewAllowed);
        }
        if (!hasSelection) {
            clearDetail();
            return;
        }

        setText(lblRequestId, "#" + request.getReportId());
        setText(lblRequestStatus, Labels.status(request.getStatus()));
        setText(lblRequestType, Labels.action(request.getActionType()));
        setText(lblSubmittedAt, Formatters.dateTime(request.getCreatedAt()));
        setText(lblJustification, request.getContent() == null || request.getContent().isBlank()
                ? "—" : request.getContent());
        setText(lblRequestedBy, Labels.personName(request.getRequester()));
        setText(lblResponsible, Labels.personName(request.getRecipient()));
        setText(lblReviewerRole, "Ρόλος ελέγχου: " + SessionContext.getRoleLabel());
        setText(lblReviewNote, reviewNote(request));

        try {
            List<RequestItem> items = requestService.findItems(request.getReportId());
            if (tblRequestItems != null) {
                tblRequestItems.setItems(FXCollections.observableArrayList(items));
            }
            availableByComponent = loadAvailability(request, items);
            if (tblRequestItems != null) {
                tblRequestItems.refresh();
            }
            setText(lblSourceStock, "Απόθεμα πηγής: " + requestService.describeSourceStock(request));
        } catch (RuntimeException error) {
            FxDialogs.error("Γραμμές αίτησης", error);
        }
    }

    /** Διαθεσιμότητα όλων των γραμμών με ένα query (το cell factory διαβάζει μόνο το map). */
    private java.util.Map<Integer, Integer> loadAvailability(ReportRequest request, List<RequestItem> items) {
        if (request == null || request.getSourceRoom() == null || items.isEmpty()) {
            return java.util.Map.of();
        }
        List<Integer> componentIds = new ArrayList<>();
        for (RequestItem item : items) {
            if (item.getComponent() != null && item.getComponent().getComponentId() != null) {
                componentIds.add(item.getComponent().getComponentId());
            }
        }
        try {
            return inventoryService.availableFor(request.getSourceRoom().getRoomId(), componentIds);
        } catch (RuntimeException error) {
            return java.util.Map.of();
        }
    }

    private void clearDetail() {
        setText(lblRequestId, "#—");
        setText(lblRequestStatus, Labels.EMPTY);
        setText(lblRequestType, Labels.EMPTY);
        setText(lblSubmittedAt, Labels.EMPTY);
        setText(lblJustification, "Επιλέξτε αίτηση από τη λίστα.");
        setText(lblRequestedBy, Labels.EMPTY);
        setText(lblResponsible, Labels.EMPTY);
        setText(lblSourceStock, Labels.EMPTY);
        setText(lblReviewNote, Labels.EMPTY);
        if (tblRequestItems != null) {
            tblRequestItems.setItems(FXCollections.observableArrayList());
        }
        if (btnApprove != null) {
            btnApprove.setDisable(true);
        }
        if (btnReject != null) {
            btnReject.setDisable(true);
        }
    }

    // ------------------------------------------------------------------
    // Ενέργειες
    // ------------------------------------------------------------------

    @FXML
    private void onNewRequest() {
        openCreateRequestModal();
    }

    @FXML
    private void onSelectTab() {
        reload();
    }

    @FXML
    private void onExportRequests() {
        if (tblRequests == null || tblRequests.getItems().isEmpty()) {
            FxDialogs.info("Εξαγωγή CSV", "Δεν υπάρχουν αιτήσεις για εξαγωγή.");
            return;
        }
        List<String> headers = List.of("ID", "Τύπος", "Αιτών", "Παραλήπτης",
                "Αίθουσα πηγής", "Αίθουσα προορισμού", "Δημιουργήθηκε", "Κατάσταση");
        List<List<String>> rows = new ArrayList<>();
        for (ReportRequest request : tblRequests.getItems()) {
            rows.add(List.of(
                    "#" + request.getReportId(),
                    Labels.action(request.getActionType()),
                    Labels.personName(request.getRequester()),
                    Labels.personName(request.getRecipient()),
                    request.getSourceRoom() == null ? "" : safe(request.getSourceRoom().getRoomCode()),
                    request.getTargetRoom() == null ? "" : safe(request.getTargetRoom().getRoomCode()),
                    Formatters.dateTime(request.getCreatedAt()),
                    Labels.status(request.getStatus())));
        }
        CsvExporter.export(window(), "requests-" + Formatters.fileStamp() + ".csv", headers, rows);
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
    private void onRejectRequest() {
        if (selectedRequest == null) {
            FxDialogs.info("Απόρριψη", "Επιλέξτε αίτηση.");
            return;
        }
        if (!canReview(selectedRequest)) {
            warnCannotReview("Απόρριψη");
            return;
        }
        Optional<String> note = FxDialogs.prompt("Απόρριψη αιτήματος #" + selectedRequest.getReportId(),
                "Αιτιολογία απόρριψης (προαιρετική):", "");
        if (note.isEmpty()) {
            return;
        }
        try {
            requestService.reject(selectedRequest.getReportId(), note.get());
            FxDialogs.info("Απόρριψη", "Το αίτημα απορρίφθηκε. Ο trigger κατέγραψε τη μετάβαση στο SystemLog.");
            reload();
        } catch (RuntimeException error) {
            FxDialogs.error("Απόρριψη", error);
        }
    }

    @FXML
    private void onApproveRequest() {
        if (selectedRequest == null) {
            FxDialogs.info("Έγκριση", "Επιλέξτε αίτηση.");
            return;
        }
        if (!canReview(selectedRequest)) {
            warnCannotReview("Έγκριση");
            return;
        }
        Integer reportId = selectedRequest.getReportId();
        if (!FxDialogs.confirm("Έγκριση αιτήματος #" + reportId,
                "Θα εκτελεστεί CALL process_request_approval(" + reportId + ", "
                        + SessionContext.getUserId() + ").\n\n"
                        + "Το απόθεμα θα ελεγχθεί και θα δεσμευτεί μέσα στη συναλλαγή· "
                        + "σε περίπτωση έλλειψης γίνεται rollback.")) {
            return;
        }
        try {
            requestService.approve(reportId);
            FxDialogs.info("Έγκριση", "Το αίτημα #" + reportId + " εγκρίθηκε και το απόθεμα ενημερώθηκε.");
            reload();
        } catch (RuntimeException error) {
            FxDialogs.error("Έγκριση", error);
        }
    }

    @FXML
    private void onRequestSelected() {
        showDetail(selectedRequest);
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
            Window owner = window();
            if (owner != null) {
                modal.initOwner(owner);
            }
            modal.setTitle("Create Request / Movement");
            modal.setScene(scene);
            modal.showAndWait();
            reload();
        } catch (IOException error) {
            FxDialogs.error("Νέα αίτηση", "Αποτυχία φόρτωσης του CreateRequestMovement.fxml.");
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private void selectTab(Tab tab) {
        activeTab = tab;
        pageIndex = 0;
        updateTabStyles();
        reload();
    }

    private void updateTabStyles() {
        Button[] tabs = {btnTabAll, btnTabIncoming, btnTabSent, btnTabShortage};
        Tab[] values = {Tab.ALL, Tab.INCOMING, Tab.SENT, Tab.SHORTAGE};
        for (int i = 0; i < tabs.length; i++) {
            Button tab = tabs[i];
            if (tab == null) {
                continue;
            }
            boolean active = values[i] == activeTab;
            // Το CSS έχει .tab-active / .tab-count-active. Το "active" είναι παλιό.
            tab.getStyleClass().remove("active");
            tab.getStyleClass().remove("tab-active");
            if (active) {
                tab.getStyleClass().add("tab-active");
            }
            Label count = tabCountLabel(tab);
            if (count != null) {
                count.getStyleClass().remove("tab-count-active");
                if (active) {
                    count.getStyleClass().add("tab-count-active");
                }
            }
        }
    }

    /** Ξαναγράφει τα νούμερα στα badges. */
    private void refreshTabCounts() {
        Integer roomScope = (SessionContext.isProfessor() || SessionContext.isLabManager())
                ? SessionContext.getRoomId() : null;
        RequestTabCounts counts = requestService.countTabs(SessionContext.getUserId(), roomScope);
        setTabCount(btnTabAll, counts.all());
        setTabCount(btnTabIncoming, counts.incoming());
        setTabCount(btnTabSent, counts.sent());
        setTabCount(btnTabShortage, counts.shortage());
    }

    private static void setTabCount(Button tab, long count) {
        Label label = tabCountLabel(tab);
        if (label != null) {
            label.setText(Formatters.number(count));
        }
    }

    /** Το Label του badge μέσα στο graphic του tab. */
    private static Label tabCountLabel(Button tab) {
        if (tab == null) {
            return null;
        }
        return tab.getGraphic() instanceof Label label ? label : null;
    }

    private String describeScope() {
        return switch (activeTab) {
            case ALL -> (SessionContext.isProfessor() || SessionContext.isLabManager())
                    && SessionContext.getRoomId() != null
                    ? "Αιτήσεις για την αίθουσα " + SessionContext.getRoomLabel()
                    : "Όλες οι αιτήσεις";
            case INCOMING -> "Εισερχόμενες προς εμένα";
            case SENT -> "Απεσταλμένες από εμένα";
            case SHORTAGE -> "Αιτήματα έλλειψης (UNIVERSITY_SHORTAGE)";
        };
    }

    private RequestStatus selectedStatus() {
        if (cmbStatusFilter == null) {
            return null;
        }
        String value = cmbStatusFilter.getSelectionModel().getSelectedItem();
        return Labels.statusOf(value);
    }

    /**
     * ADMIN βλέπει όλα. PROFESSOR/LAB_MANAGER μόνο όσα έχουν αυτούς recipient.
     * Τα UNIVERSITY_SHORTAGE (παροχή υλικού) εγκρίνονται μόνο από ADMIN.
     */
    private boolean canReview(ReportRequest request) {
        if (request == null) {
            return false;
        }
        if (SessionContext.isAdmin()) {
            return true;
        }
        if (!SessionContext.isProfessor() && !SessionContext.isLabManager()) {
            return false;
        }
        if (request.getActionType() == ActionType.UNIVERSITY_SHORTAGE) {
            return false;
        }
        Integer userId = SessionContext.getUserId();
        Integer recipientId = request.getRecipient() == null
                ? null : request.getRecipient().getUserId();
        return userId != null && userId.equals(recipientId);
    }

    /** Εξηγεί γιατί δεν επιτρέπεται η έγκριση/απόρριψη της επιλεγμένης αίτησης. */
    private void warnCannotReview(String title) {
        if (selectedRequest != null
                && selectedRequest.getActionType() == ActionType.UNIVERSITY_SHORTAGE) {
            FxDialogs.warn(title, "Τα αιτήματα παροχής υλικού εγκρίνονται μόνο από διαχειριστή.");
        } else {
            FxDialogs.warn(title, "Μπορείτε να εγκρίνετε ή να απορρίψετε μόνο αιτήματα "
                    + "που απευθύνονται σε εσάς.");
        }
    }

    private int availableStock(RequestItem item) {
        if (item == null || item.getComponent() == null) {
            return 0;
        }
        Integer value = availableByComponent.get(item.getComponent().getComponentId());
        return value == null ? 0 : value;
    }

    private static String reviewNote(ReportRequest request) {
        if (request == null) {
            return Labels.EMPTY;
        }
        return switch (request.getStatus()) {
            case PENDING -> "Εκκρεμεί έγκριση ή απόρριψη.";
            case APPROVED -> "Εγκρίθηκε — το απόθεμα ενημερώθηκε από τη διαδικασία.";
            case REJECTED -> {
                String note = Labels.rejectionNote(request.getContent());
                yield note.isBlank() ? "Απορρίφθηκε (χωρίς αιτιολογία)." : note;
            }
        };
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
        if (containerRequestsMovements != null && containerRequestsMovements.getScene() != null) {
            return containerRequestsMovements.getScene().getWindow();
        }
        return null;
    }

    private static void wire(Button button, Runnable action) {
        if (button != null) {
            button.setOnAction(event -> action.run());
        }
    }
}
