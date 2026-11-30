package com.example.compview.controllers;

import com.example.compview.service.AuthService;
import com.example.compview.service.SessionContext;
import com.example.compview.ui.ConcurrencyDemoDialog;
import com.example.compview.util.FxDialogs;
import com.example.compview.util.Labels;
import com.example.compview.util.NavTarget;
import com.example.compview.util.Navigation;
import com.example.compview.util.PayloadAware;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Controller του {@code MainLayout.fxml}.
 *
 * <p>Διαχειρίζεται το sidebar navigation: φορτώνει δυναμικά ένα view μέσα στο
 * {@code contentArea} (StackPane) με ρητά ορισμένο controller, κρατά ένα μόνο ενεργό
 * nav item και εμφανίζει τον συνδεδεμένο χρήστη ({@link SessionContext}). Είναι
 * επίσης ο {@link Navigation.Handler} της εφαρμογής, ώστε τα επιμέρους views να
 * μπορούν να ζητήσουν μετάβαση (π.χ. «άνοιξε τα αποθέματα της αίθουσας 3»).</p>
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

    private final AuthService authService = new AuthService();
    private final Navigation.Handler navigationHandler = this::handleNavigation;

    @FXML
    public void initialize() {
        Navigation.register(navigationHandler);
        renderProfile();
        showDashboard();
    }

    // ------------------------------------------------------------------
    // Navigation
    // ------------------------------------------------------------------

    @FXML
    private void showDashboard() {
        openView(NavTarget.DASHBOARD, null);
    }

    @FXML
    private void showRoomInventory() {
        openView(NavTarget.ROOM_INVENTORY, null);
    }

    @FXML
    private void showComponentCatalog() {
        openView(NavTarget.COMPONENT_CATALOG, null);
    }

    @FXML
    private void showRequestsMovements() {
        openView(NavTarget.REQUESTS, null);
    }

    @FXML
    private void showDynamicSearch() {
        openView(NavTarget.DYNAMIC_SEARCH, null);
    }

    @FXML
    private void showSystemAuditLog() {
        openView(NavTarget.AUDIT_LOG, null);
    }

    /** Κλήση από άλλα views μέσω {@link Navigation#go(NavTarget, Object)}. */
    private void handleNavigation(NavTarget target, Object payload) {
        openView(target, payload);
    }

    private void openView(NavTarget target, Object payload) {
        switch (target) {
            case DASHBOARD -> loadView("/fxml/Dashboard.fxml",
                    DashboardController::new, btnNavDashboard, payload,
                    "Dashboard", "Επισκόπηση αποθέματος, αιτήσεων και κινήσεων");
            case ROOM_INVENTORY -> loadView("/fxml/RoomInventory.fxml",
                    RoomInventoryController::new, btnNavRoomInventory, payload,
                    "Απόθεμα Αίθουσας", "Εξαρτήματα, ποσότητες και όρια ειδοποίησης");
            case COMPONENT_CATALOG -> loadView("/fxml/ComponentCatalog.fxml",
                    ComponentCatalogController::new, btnNavCatalog, payload,
                    "Κατάλογος Εξαρτημάτων", "Master κατάλογος και διαθεσιμότητα ανά αίθουσα");
            case REQUESTS -> loadView("/fxml/RequestsMovements.fxml",
                    RequestsMovementsController::new, btnNavRequests, payload,
                    "Αιτήσεις & Κινήσεις", "Έγκριση, απόρριψη και παρακολούθηση αιτήσεων");
            case DYNAMIC_SEARCH -> loadView("/fxml/DynSearchReports.fxml",
                    DynSearchReportsController::new, btnNavSearch, payload,
                    "Δυναμική Αναζήτηση", "Φίλτρα, στατιστικά και εξαγωγή αποτελεσμάτων");
            case AUDIT_LOG -> loadView("/fxml/SystemAuditLog.fxml",
                    SystemAuditLogController::new, btnNavAuditLog, payload,
                    "System Audit Log", "Read-only ιστορικό ενεργειών (append-only)");
        }
    }

    // ------------------------------------------------------------------
    // Logout
    // ------------------------------------------------------------------

    @FXML
    private void handleLogout() {
        if (!FxDialogs.confirm("Αποσύνδεση", "Θέλετε να αποσυνδεθείτε από το CompView;")) {
            return;
        }
        try {
            authService.logout();
        } catch (RuntimeException error) {
            FxDialogs.error("Αποσύνδεση", error);
        }
        Navigation.unregister(navigationHandler);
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
        } catch (IOException error) {
            FxDialogs.error("Αποσύνδεση", "Αποτυχία φόρτωσης του SignIn.fxml.");
        }
    }

    // ------------------------------------------------------------------
    // Help / diagnostics
    // ------------------------------------------------------------------

    @FXML
    private void showHelpDocumentation() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("CompView · Βοήθεια");
        dialog.setHeaderText("Οδηγός χρήσης & διαγνωστικά");
        Window owner = window();
        if (owner != null) {
            dialog.initOwner(owner);
        }

        ButtonType concurrency = new ButtonType("Δοκιμή ταυτόχρονης δέσμευσης", ButtonBar.ButtonData.OTHER);
        ButtonType close = new ButtonType("Κλείσιμο", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(concurrency, close);

        Label content = new Label(
                "• Dashboard: KPIs, κατανομή αποθέματος ανά αίθουσα και αιτήματα που χρειάζονται προσοχή.\n"
                        + "• Απόθεμα Αίθουσας: φίλτρα, δέσμευση (Reserve), καταστροφή (Destruction) και "
                        + "αίτημα ανεφοδιασμού (Request Supply → CALL check_and_create_shortage). Δεξί κλικ "
                        + "στον πίνακα για CRUD και για τη δοκιμή ταυτόχρονης δέσμευσης.\n"
                        + "• Κατάλογος: master εξαρτήματα, απόθεμα ανά αίθουσα, CRUD με δεξί κλικ.\n"
                        + "• Αιτήσεις: δημιουργία Master-Detail, έγκριση μέσω CALL process_request_approval, "
                        + "απόρριψη και παρακολούθηση.\n"
                        + "• Δυναμική Αναζήτηση: 5 HQL αναζητήσεις (διαθεσιμότητα, μεταφορές, καταστροφές, "
                        + "παρακολούθηση αιτήσεων, ελλείψεις).\n"
                        + "• Audit Log: read-only πίνακας SystemLog.\n\n"
                        + "Η δοκιμή ταυτόχρονης δέσμευσης εκτελεί δύο συναλλαγές REPEATABLE READ με "
                        + "PESSIMISTIC_WRITE lock στην ίδια γραμμή αποθέματος και δείχνει live την αναμονή "
                        + "και το rollback.");
        content.setWrapText(true);
        content.setMaxWidth(600);
        dialog.getDialogPane().setContent(content);

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isPresent() && result.get() == concurrency) {
            ConcurrencyDemoDialog.show(owner, null, null, null);
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /**
     * Φορτώνει ένα view-FXML μέσα στο {@code contentArea} με ρητά ορισμένο controller
     * (τα view-FXML δεν δηλώνουν {@code fx:controller}) και του περνά το payload.
     */
    private void loadView(String fxmlPath, Supplier<Object> controllerFactory, Button activeButton,
                          Object payload, String title, String subtitle) {
        try {
            FXMLLoader loader = new FXMLLoader(MainLayoutController.class.getResource(fxmlPath));
            Object controller = controllerFactory.get();
            loader.setController(controller);
            Parent root = loader.load();

            if (payload != null && controller instanceof PayloadAware aware) {
                aware.onPayload(payload);
            }
            if (contentArea != null) {
                contentArea.getChildren().setAll(root);
            }
            setActiveNav(activeButton);
            if (workspaceTitle != null) {
                workspaceTitle.setText(title);
            }
            if (workspaceSubtitle != null) {
                workspaceSubtitle.setText(subtitle);
            }
        } catch (IOException error) {
            System.err.println("[MainLayout] Αποτυχία φόρτωσης του " + fxmlPath);
            error.printStackTrace();
            FxDialogs.error("Πλοήγηση", "Δεν ήταν δυνατή η φόρτωση της οθόνης.");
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

    private void renderProfile() {
        if (userNameLabel != null) {
            userNameLabel.setText(SessionContext.isSignedIn() ? SessionContext.getDisplayName() : Labels.EMPTY);
        }
        if (userRoleBadge != null) {
            userRoleBadge.setText(SessionContext.isSignedIn() ? SessionContext.getRoleLabel() : Labels.EMPTY);
        }
        if (userRoomLabel != null) {
            userRoomLabel.setText(SessionContext.isSignedIn() ? SessionContext.getRoomLabel() : Labels.EMPTY);
        }
    }

    private Window window() {
        if (rootLayout != null && rootLayout.getScene() != null) {
            return rootLayout.getScene().getWindow();
        }
        return null;
    }
}
