package com.example.compview.controllers;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * Controller του {@code MainLayout.fxml}.
 *
 * <p>Διαχειρίζεται το sidebar navigation: φορτώνει δυναμικά ένα view μέσα στο
 * {@code contentArea} (StackPane) και κρατά ένα μόνο ενεργό nav item. Το logout
 * αντικαθιστά τη σκηνή του ίδιου Stage με το {@code SignIn.fxml}.</p>
 *
 * <p>Επειδή τα επιμέρους view-FXML δεν δηλώνουν {@code fx:controller}, ο
 * controller τους ορίζεται προγραμματιστικά με
 * {@code loader.setController(new ...Controller())} πριν το {@code load()}.</p>
 */
public class MainLayoutController {

    @FXML private BorderPane rootLayout;
    @FXML private VBox sidebar;
    @FXML private VBox pnlBrand;
    @FXML private Label brandWordmark;
    @FXML private Label brandSubtitle;
    @FXML private VBox navMenu;
    @FXML private Button btnNavDashboard;
    @FXML private Button btnNavRoomInventory;
    @FXML private Button btnNavCatalog;
    @FXML private Button btnNavRequests;
    @FXML private Button btnNavSearch;
    @FXML private Button btnNavAuditLog;
    @FXML private VBox pnlWorkspaceCard;
    @FXML private Label workspaceTitle;
    @FXML private Label workspaceSubtitle;
    @FXML private Button btnHelp;
    @FXML private VBox profileCard;
    @FXML private Label userNameLabel;
    @FXML private Label userRoleBadge;
    @FXML private Label userRoomLabel;
    @FXML private Button logoutButton;
    @FXML private StackPane contentArea;

    private static final String STYLESHEET = "/css/styles.css";

    @FXML
    public void initialize() {
        // Αρχική προβολή: Dashboard μέσα στο contentArea.
        showDashboard();
    }

    // ------------------------------------------------------------------
    // Navigation
    // ------------------------------------------------------------------

    @FXML
    private void showDashboard() {
        loadView("/fxml/Dashboard.fxml", new DashboardController(), btnNavDashboard);
    }

    @FXML
    private void showRoomInventory() {
        loadView("/fxml/RoomInventory.fxml", new RoomInventoryController(), btnNavRoomInventory);
    }

    @FXML
    private void showComponentCatalog() {
        loadView("/fxml/ComponentCatalog.fxml", new ComponentCatalogController(), btnNavCatalog);
    }

    @FXML
    private void showRequestsMovements() {
        loadView("/fxml/RequestsMovements.fxml", new RequestsMovementsController(), btnNavRequests);
    }

    @FXML
    private void showDynamicSearch() {
        loadView("/fxml/DynSearchReports.fxml", new DynSearchReportsController(), btnNavSearch);
    }

    @FXML
    private void showSystemAuditLog() {
        loadView("/fxml/SystemAuditLog.fxml", new SystemAuditLogController(), btnNavAuditLog);
    }

    @FXML
    private void showHelpDocumentation() {
        System.out.println("[MainLayout] showHelpDocumentation()");
    }

    // ------------------------------------------------------------------
    // Logout
    // ------------------------------------------------------------------

    @FXML
    private void handleLogout() {
        try {
            FXMLLoader loader = new FXMLLoader(MainLayoutController.class.getResource("/fxml/SignIn.fxml"));
            // Το SignIn.fxml δεν δηλώνει fx:controller.
            loader.setController(new SignInController());
            Parent root = loader.load();

            Scene scene = new Scene(root, 1440, 900);
            var css = MainLayoutController.class.getResource(STYLESHEET);
            if (css != null) {
                scene.getStylesheets().add(css.toExternalForm());
            }

            Stage stage = (Stage) rootLayout.getScene().getWindow();
            stage.setScene(scene);
            stage.show();
        } catch (IOException e) {
            System.err.println("[MainLayout] Αποτυχία φόρτωσης του SignIn.fxml");
            e.printStackTrace();
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /**
     * Φορτώνει ένα view-FXML μέσα στο {@code contentArea} με ρητά ορισμένο
     * controller (τα view-FXML δεν δηλώνουν {@code fx:controller}).
     */
    private void loadView(String fxmlPath, Object controller, Button activeButton) {
        try {
            FXMLLoader loader = new FXMLLoader(MainLayoutController.class.getResource(fxmlPath));
            loader.setController(controller);
            Parent root = loader.load();

            if (contentArea != null) {
                contentArea.getChildren().setAll(root);
            }
            setActiveNav(activeButton);
        } catch (IOException e) {
            System.err.println("[MainLayout] Αποτυχία φόρτωσης του " + fxmlPath);
            e.printStackTrace();
        }
    }

    /** Κρατά μόνο ένα nav item με την κλάση {@code active}. */
    private void setActiveNav(Button activeButton) {
        Button[] navButtons = {
                btnNavDashboard, btnNavRoomInventory, btnNavCatalog,
                btnNavRequests, btnNavSearch, btnNavAuditLog
        };
        for (Button button : navButtons) {
            if (button == null) {
                continue;
            }
            button.getStyleClass().remove("active");
            if (button == activeButton) {
                button.getStyleClass().add("active");
            }
        }
    }
}
