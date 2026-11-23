package com.example.compview.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Controller του {@code RoomInventory.fxml} (root: {@code VBox containerRoomInventory}).
 * Τα TableView/TableColumn χρησιμοποιούν raw types μέχρι να υπάρξουν τα model classes.
 */
public class RoomInventoryController {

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
    @FXML private TableView tblRoomInventory;
    @FXML private TableColumn colCode;
    @FXML private TableColumn colName;
    @FXML private TableColumn colTechSpecs;
    @FXML private TableColumn colCategory;
    @FXML private TableColumn colQuantity;
    @FXML private TableColumn colMinThreshold;
    @FXML private TableColumn colStatus;
    @FXML private TableColumn colActions;
    @FXML private HBox pnlPagination;
    @FXML private Label lblShowingRange;
    @FXML private Button btnPagerPrev;
    @FXML private Button btnPage1;
    @FXML private Button btnPage2;
    @FXML private Button btnPageLast;
    @FXML private Button btnPagerNext;

    @FXML
    private void initialize() {
        wire(btnExportCSV, this::onExportInventory);
        wire(btnPagerPrev, this::onPreviousPage);
        wire(btnPage1, this::onPage);
        wire(btnPage2, this::onPage);
        wire(btnPageLast, this::onPage);
        wire(btnPagerNext, this::onNextPage);
    }

    @FXML
    private void onExportInventory() {
        System.out.println("[RoomInventory] onExportInventory()");
    }

    @FXML
    private void onPreviousPage() {
        System.out.println("[RoomInventory] onPreviousPage()");
    }

    @FXML
    private void onPage() {
        System.out.println("[RoomInventory] onPage()");
    }

    @FXML
    private void onNextPage() {
        System.out.println("[RoomInventory] onNextPage()");
    }

    private static void wire(Button button, Runnable action) {
        if (button != null) {
            button.setOnAction(event -> action.run());
        }
    }
}
