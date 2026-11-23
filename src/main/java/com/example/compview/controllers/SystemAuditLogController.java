package com.example.compview.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Controller του {@code SystemAuditLog.fxml} (root: {@code VBox containerAuditLog}).
 * View μόνο για ανάγνωση — καμία εγγραφή. Τα TableView/TableColumn χρησιμοποιούν
 * raw types μέχρι να υπάρξουν τα model classes.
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
    @FXML private TableView tblAuditLog;
    @FXML private TableColumn colLogId;
    @FXML private TableColumn colActor;
    @FXML private TableColumn colResponsible;
    @FXML private TableColumn colActionType;
    @FXML private TableColumn colStatusTransition;
    @FXML private TableColumn colDetails;
    @FXML private TableColumn colTimestamp;
    @FXML private Label lblShowingRange;
    @FXML private Label lblSortHint;
    @FXML private Label lblPageIndicator;
    @FXML private Button btnPrevPage;
    @FXML private Button btnNextPage;

    @FXML
    private void initialize() {
        wire(btnExportAuditLog, this::onExportAuditLog);
        wire(btnPrevPage, this::onPreviousPage);
        wire(btnNextPage, this::onNextPage);
    }

    @FXML
    private void onExportAuditLog() {
        System.out.println("[SystemAuditLog] onExportAuditLog()");
    }

    @FXML
    private void onPreviousPage() {
        System.out.println("[SystemAuditLog] onPreviousPage()");
    }

    @FXML
    private void onNextPage() {
        System.out.println("[SystemAuditLog] onNextPage()");
    }

    private static void wire(Button button, Runnable action) {
        if (button != null) {
            button.setOnAction(event -> action.run());
        }
    }
}
