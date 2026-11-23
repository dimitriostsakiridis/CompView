package com.example.compview.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Controller του {@code ComponentCatalog.fxml} (root: {@code VBox containerComponentCatalog}).
 * Τα TableView/TableColumn χρησιμοποιούν raw types μέχρι να υπάρξουν τα model classes.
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
    @FXML private TableView tblComponentCatalog;
    @FXML private TableColumn colCode;
    @FXML private TableColumn colName;
    @FXML private TableColumn colTechSpecs;
    @FXML private TableColumn colCategory;
    @FXML private TableColumn colPackage;
    @FXML private TableColumn colLabsWithStock;
    @FXML private TableColumn colTotalStock;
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
    @FXML private TableView tblStockByRoom;
    @FXML private TableColumn colRoomName;
    @FXML private TableColumn colQuantity;
    @FXML private TableColumn colThreshold;
    @FXML private Button btnOpenInRoomInventory;

    @FXML
    private void initialize() {
        wire(btnExportCatalog, this::onExportCatalog);
        wire(btnChipAll, this::onCategoryChip);
        wire(btnChipPassive, this::onCategoryChip);
        wire(btnChipICs, this::onCategoryChip);
        wire(btnChipBoards, this::onCategoryChip);
        wire(btnChipDiscrete, this::onCategoryChip);
        wire(btnChipConnectors, this::onCategoryChip);
        wire(btnChipMore, this::onCategoryChip);
        wire(btnPrevPage, this::onPreviousPage);
        wire(btnNextPage, this::onNextPage);
        wire(btnOpenInRoomInventory, this::onOpenRoomInventory);
        if (lnkDatasheet != null) {
            lnkDatasheet.setOnAction(event -> onOpenDatasheet());
        }
    }

    @FXML
    private void onExportCatalog() {
        System.out.println("[ComponentCatalog] onExportCatalog()");
    }

    @FXML
    private void onCategoryChip() {
        System.out.println("[ComponentCatalog] onCategoryChip()");
    }

    @FXML
    private void onPreviousPage() {
        System.out.println("[ComponentCatalog] onPreviousPage()");
    }

    @FXML
    private void onNextPage() {
        System.out.println("[ComponentCatalog] onNextPage()");
    }

    @FXML
    private void onOpenDatasheet() {
        System.out.println("[ComponentCatalog] onOpenDatasheet()");
    }

    @FXML
    private void onOpenRoomInventory() {
        System.out.println("[ComponentCatalog] onOpenRoomInventory()");
    }

    @FXML
    private void onComponentSelected() {
        System.out.println("[ComponentCatalog] onComponentSelected()");
    }

    private static void wire(Button button, Runnable action) {
        if (button != null) {
            button.setOnAction(event -> action.run());
        }
    }
}
