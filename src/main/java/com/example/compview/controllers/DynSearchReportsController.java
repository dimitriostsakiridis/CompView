package com.example.compview.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Controller του {@code DynSearchReports.fxml} (root: {@code VBox containerDynSearch}).
 * Τα TableView/TableColumn χρησιμοποιούν raw types μέχρι να υπάρξουν τα model classes.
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
    @FXML private TableView tblSearchResults;
    @FXML private TableColumn colRecordId;
    @FXML private TableColumn colComponentCode;
    @FXML private TableColumn colActionType;
    @FXML private TableColumn colRoomRoute;
    @FXML private TableColumn colStatus;
    @FXML private TableColumn colDate;
    @FXML private TableColumn colQuantity;

    @FXML
    private void initialize() {
        wire(btnSaveQuery, this::onSaveQuery);
        wire(btnExecuteSearch, this::onExecuteSearch);
        wire(btnResetFilters, this::onResetFilters);
        wire(btnExportCSV, this::onExportCsv);
        wire(btnPrevPage, this::onPreviousPage);
        wire(btnNextPage, this::onNextPage);
    }

    @FXML
    private void onExecuteSearch() {
        System.out.println("[DynSearchReports] onExecuteSearch()");
    }

    @FXML
    private void onResetFilters() {
        System.out.println("[DynSearchReports] onResetFilters()");
    }

    @FXML
    private void onSaveQuery() {
        System.out.println("[DynSearchReports] onSaveQuery()");
    }

    @FXML
    private void onExportCsv() {
        System.out.println("[DynSearchReports] onExportCsv()");
    }

    @FXML
    private void onPreviousPage() {
        System.out.println("[DynSearchReports] onPreviousPage()");
    }

    @FXML
    private void onNextPage() {
        System.out.println("[DynSearchReports] onNextPage()");
    }

    private static void wire(Button button, Runnable action) {
        if (button != null) {
            button.setOnAction(event -> action.run());
        }
    }
}
