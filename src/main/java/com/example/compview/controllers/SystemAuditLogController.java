package com.example.compview.controllers;

import com.example.compview.dto.LogFilter;
import com.example.compview.dto.Page;
import com.example.compview.dto.UserOption;
import com.example.compview.model.SystemLog;
import com.example.compview.service.AuditLogService;
import com.example.compview.util.CsvExporter;
import com.example.compview.util.FxDialogs;
import com.example.compview.util.Formatters;
import com.example.compview.util.Labels;
import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Controller του {@code SystemAuditLog.fxml} — <b>read-only</b> προβολή του πίνακα
 * {@code SystemLog}.
 *
 * <p>Καμία ενέργεια εγγραφής/διαγραφής: τα rows γράφονται αποκλειστικά από τον trigger
 * {@code trg_audit_report_request}. Υπάρχουν μόνο φίλτρα (ημερομηνίες, actor, τύπος
 * ενέργειας, κείμενο), pagination και εξαγωγή CSV.</p>
 */
public class SystemAuditLogController {

    @FXML private VBox containerAuditLog;
    @FXML private HBox pnlPageHeader;
    @FXML private HBox pnlReadOnlyBanner;
    @FXML private HBox pnlFilterRow;
    @FXML private HBox pnlLogFooter;
    @FXML private Label lblPageTitle;
    @FXML private Label lblPageSubtitle;
    @FXML private Button btnExportAuditLog;
    @FXML private Label lblBannerTitle;
    @FXML private Label lblBannerNote;
    @FXML private Label lblAppendOnlyTag;
    @FXML private ComboBox<String> cmbLogDateRange;
    @FXML private ComboBox<String> cmbLogActor;
    @FXML private ComboBox<String> cmbLogActionFilter;
    @FXML private TextField txtLogSearch;
    @FXML private VBox pnlLogTable;
    @FXML private TableView<SystemLog> tblAuditLog;
    @FXML private TableColumn<SystemLog, String> colLogId;
    @FXML private TableColumn<SystemLog, String> colActor;
    @FXML private TableColumn<SystemLog, String> colResponsible;
    @FXML private TableColumn<SystemLog, String> colActionType;
    @FXML private TableColumn<SystemLog, String> colStatusTransition;
    @FXML private TableColumn<SystemLog, String> colDetails;
    @FXML private TableColumn<SystemLog, LocalDateTime> colTimestamp;
    @FXML private Label lblShowingRange;
    @FXML private Label lblSortHint;
    @FXML private Label lblPageIndicator;
    @FXML private Button btnPrevPage;
    @FXML private Button btnNextPage;

    private static final int PAGE_SIZE = LogFilter.PAGE_SIZE;

    private static final String RANGE_TODAY = "Σήμερα";
    private static final String RANGE_7 = "Τελευταίες 7 ημέρες";
    private static final String RANGE_30 = "Τελευταίες 30 ημέρες";
    private static final String RANGE_ALL = "Όλο το ιστορικό";

    private final AuditLogService auditLogService = new AuditLogService();
    private final PauseTransition searchDebounce = new PauseTransition(Duration.millis(300));

    private List<UserOption> actors = List.of();
    private List<String> actionTypes = List.of();
    private int pageIndex;
    private long totalElements;

    @FXML
    private void initialize() {
        wire(btnExportAuditLog, this::onExportAuditLog);
        wire(btnPrevPage, this::onPreviousPage);
        wire(btnNextPage, this::onNextPage);

        setText(lblBannerTitle, "Read-only audit trail");
        setText(lblBannerNote, "Ο πίνακας SystemLog είναι append-only: εγγραφές γίνονται μόνο από trigger.");
        setText(lblAppendOnlyTag, "APPEND-ONLY");
        setText(lblSortHint, "Ταξινόμηση: νεότερα πρώτα (logged_at desc)");

        configureFilters();
        configureTable();
        reload();
    }

    // ------------------------------------------------------------------
    // Φίλτρα
    // ------------------------------------------------------------------

    private void configureFilters() {
        if (cmbLogDateRange != null) {
            cmbLogDateRange.setItems(FXCollections.observableArrayList(
                    RANGE_TODAY, RANGE_7, RANGE_30, RANGE_ALL));
            cmbLogDateRange.getSelectionModel().select(RANGE_ALL);
            cmbLogDateRange.setOnAction(event -> {
                pageIndex = 0;
                reload();
            });
        }

        if (cmbLogActor != null) {
            List<String> labels = new ArrayList<>();
            labels.add("Όλοι οι χρήστες");
            try {
                actors = auditLogService.findActorOptions();
            } catch (RuntimeException error) {
                FxDialogs.error("Audit log", error);
                actors = List.of();
            }
            for (UserOption actor : actors) {
                labels.add(actor.displayName());
            }
            cmbLogActor.setItems(FXCollections.observableArrayList(labels));
            cmbLogActor.getSelectionModel().selectFirst();
            cmbLogActor.setOnAction(event -> {
                pageIndex = 0;
                reload();
            });
        }

        if (cmbLogActionFilter != null) {
            List<String> labels = new ArrayList<>();
            labels.add("Όλοι οι τύποι");
            try {
                actionTypes = auditLogService.findActionTypes();
            } catch (RuntimeException error) {
                actionTypes = List.of();
            }
            labels.addAll(actionTypes);
            cmbLogActionFilter.setItems(FXCollections.observableArrayList(labels));
            cmbLogActionFilter.getSelectionModel().selectFirst();
            cmbLogActionFilter.setOnAction(event -> {
                pageIndex = 0;
                reload();
            });
        }

        if (txtLogSearch != null) {
            txtLogSearch.setOnAction(event -> {
                pageIndex = 0;
                reload();
            });
            searchDebounce.setOnFinished(event -> {
                pageIndex = 0;
                reload();
            });
            txtLogSearch.textProperty().addListener(
                    (observable, oldValue, newValue) -> searchDebounce.playFromStart());
        }
    }

    private void configureTable() {
        if (tblAuditLog == null) {
            return;
        }
        colLogId.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null || cd.getValue().getLogId() == null
                        ? "" : String.valueOf(cd.getValue().getLogId())));
        colActor.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null ? Labels.EMPTY : Labels.personName(cd.getValue().getActor())));
        colResponsible.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null ? Labels.EMPTY : Labels.personName(cd.getValue().getResponsible())));
        colActionType.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null ? Labels.EMPTY : actionLabel(cd.getValue().getActionType())));
        colStatusTransition.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null ? Labels.EMPTY : transition(cd.getValue())));
        colDetails.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                cd.getValue() == null ? Labels.EMPTY
                        : Formatters.shortText(cd.getValue().getDetails(), 90)));
        colTimestamp.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(
                cd.getValue() == null ? null : cd.getValue().getLoggedAt()));
        colTimestamp.setCellFactory(column -> new TableCell<SystemLog, LocalDateTime>() {
            @Override
            protected void updateItem(LocalDateTime value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : Formatters.dateTime(value));
            }
        });

        tblAuditLog.setPlaceholder(new Label("Δεν υπάρχουν εγγραφές για τα φίλτρα."));
    }

    // ------------------------------------------------------------------
    // Φόρτωση
    // ------------------------------------------------------------------

    private void reload() {
        LogFilter filter = new LogFilter(
                rangeStart(), null, selectedActorId(), selectedActionType(),
                txtLogSearch == null ? null : txtLogSearch.getText(),
                pageIndex, PAGE_SIZE);
        try {
            Page<SystemLog> page = auditLogService.search(filter);
            totalElements = page.totalElements();
            if (tblAuditLog != null) {
                tblAuditLog.setItems(FXCollections.observableArrayList(page.content()));
            }
            setText(lblShowingRange, page.rangeLabel());
            setText(lblPageIndicator, "Σελίδα " + (page.pageIndex() + 1) + " / " + page.totalPages());
            if (btnPrevPage != null) {
                btnPrevPage.setDisable(!page.hasPrevious());
            }
            if (btnNextPage != null) {
                btnNextPage.setDisable(!page.hasNext());
            }
        } catch (RuntimeException error) {
            FxDialogs.error("Audit log", error);
        }
    }

    // ------------------------------------------------------------------
    // Ενέργειες
    // ------------------------------------------------------------------

    @FXML
    private void onExportAuditLog() {
        if (tblAuditLog == null || tblAuditLog.getItems().isEmpty()) {
            FxDialogs.info("Εξαγωγή CSV", "Δεν υπάρχουν εγγραφές για εξαγωγή.");
            return;
        }
        List<String> headers = List.of("Log ID", "Actor", "Υπεύθυνος", "Τύπος",
                "Μετάβαση", "Λεπτομέρειες", "Χρονική σήμανση");
        List<List<String>> rows = new ArrayList<>();
        for (SystemLog log : tblAuditLog.getItems()) {
            rows.add(List.of(
                    log.getLogId() == null ? "" : String.valueOf(log.getLogId()),
                    Labels.personName(log.getActor()),
                    Labels.personName(log.getResponsible()),
                    safe(log.getActionType()),
                    transition(log),
                    safe(log.getDetails()),
                    Formatters.dateTime(log.getLoggedAt())));
        }
        CsvExporter.export(window(), "system-audit-log-" + Formatters.fileStamp() + ".csv", headers, rows);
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

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private LocalDate rangeStart() {
        if (cmbLogDateRange == null) {
            return null;
        }
        String value = cmbLogDateRange.getSelectionModel().getSelectedItem();
        if (RANGE_TODAY.equals(value)) {
            return LocalDate.now();
        }
        if (RANGE_7.equals(value)) {
            return LocalDate.now().minusDays(7);
        }
        if (RANGE_30.equals(value)) {
            return LocalDate.now().minusDays(30);
        }
        return null;
    }

    private Integer selectedActorId() {
        if (cmbLogActor == null) {
            return null;
        }
        int index = cmbLogActor.getSelectionModel().getSelectedIndex();
        if (index <= 0 || index - 1 >= actors.size()) {
            return null;
        }
        return actors.get(index - 1).userId();
    }

    private String selectedActionType() {
        if (cmbLogActionFilter == null) {
            return null;
        }
        int index = cmbLogActionFilter.getSelectionModel().getSelectedIndex();
        return index <= 0 ? null : cmbLogActionFilter.getSelectionModel().getSelectedItem();
    }

    /** Ο {@code system_log.action_type} αποθηκεύεται ως κείμενο (enum name). */
    private static String actionLabel(String actionType) {
        if (actionType == null) {
            return Labels.EMPTY;
        }
        try {
            return Labels.action(com.example.compview.model.ActionType.valueOf(actionType));
        } catch (IllegalArgumentException error) {
            return actionType;
        }
    }

    private static String transition(SystemLog log) {
        if (log == null) {
            return Labels.EMPTY;
        }
        String oldStatus = log.getOldStatus();
        String newStatus = log.getNewStatus();
        if (oldStatus == null || oldStatus.isBlank()) {
            return newStatus == null ? Labels.EMPTY : "→ " + newStatus;
        }
        return oldStatus + " → " + (newStatus == null ? Labels.EMPTY : newStatus);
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
        if (containerAuditLog != null && containerAuditLog.getScene() != null) {
            return containerAuditLog.getScene().getWindow();
        }
        return null;
    }

    private static void wire(Button button, Runnable action) {
        if (button != null) {
            button.setOnAction(event -> action.run());
        }
    }
}
