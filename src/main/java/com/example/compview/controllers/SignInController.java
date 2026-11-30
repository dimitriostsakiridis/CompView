package com.example.compview.controllers;

import com.example.compview.model.AppUser;
import com.example.compview.model.UserRole;
import com.example.compview.service.AuthService;
import com.example.compview.util.ErrorTranslator;
import com.example.compview.util.FxDialogs;
import com.example.compview.util.Labels;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.List;

/**
 * Controller του {@code SignIn.fxml} (root: {@code StackPane scrSignIn}).
 *
 * <p>Η σύνδεση γίνεται πραγματικά μέσω {@link AuthService} (HQL στο {@code AppUser}).
 * Με επιτυχία, το ίδιο Stage αντικαθίσταται από το {@code MainLayout.fxml}.</p>
 */
public class SignInController {

    @FXML private StackPane scrSignIn;
    @FXML private VBox pnlSignInPage;
    @FXML private VBox pnlSignInBody;
    @FXML private VBox pnlLoginCard;
    @FXML private VBox pnlLoginHeader;
    @FXML private HBox pnlTopBar;
    @FXML private HBox pnlRolePresets;
    @FXML private HBox pnlBottomBar;
    @FXML private Label lblBrandWordmark;
    @FXML private Label lblBrandTagline;
    @FXML private Label lblDepartment;
    @FXML private Label lblLoginTitle;
    @FXML private Label lblLoginSubtitle;
    @FXML private TextField txtUsername;
    @FXML private PasswordField txtPassword;
    @FXML private ComboBox<String> cmbRole;
    @FXML private Hyperlink lnkForgotPassword;
    @FXML private Label lblErrorMessage;
    @FXML private Label lblNeedAccess;
    @FXML private Label lblRoleHint;
    @FXML private Label lblAppVersion;
    @FXML private Button btnSignIn;
    @FXML private Button btnRoleProfessor;
    @FXML private Button btnRoleLabManager;
    @FXML private Button btnRoleAdmin;

    private static final String STYLESHEET = "/css/styles.css";

    private final AuthService authService = new AuthService();

    @FXML
    private void initialize() {
        if (cmbRole != null) {
            List<String> roles = Labels.roles();
            cmbRole.getItems().setAll(roles);
            cmbRole.getSelectionModel().select(0);
            cmbRole.valueProperty().addListener((observable, oldValue, newValue) -> updateRoleHint());
        }
        updateRoleHint();
        hideError();

        if (btnSignIn != null) {
            btnSignIn.setDefaultButton(true);
            btnSignIn.setOnAction(event -> onSignIn());
        }
        if (lnkForgotPassword != null) {
            lnkForgotPassword.setOnAction(event -> onForgotPassword());
        }
        if (txtPassword != null) {
            txtPassword.setOnAction(event -> onSignIn());
        }
        wire(btnRoleProfessor, () -> applyPreset(UserRole.PROFESSOR, "prof.papadopoulos"));
        wire(btnRoleLabManager, () -> applyPreset(UserRole.LAB_MANAGER, "lab.manager.a"));
        wire(btnRoleAdmin, () -> applyPreset(UserRole.ADMIN, "admin"));
    }

    // ------------------------------------------------------------------
    // Sign in
    // ------------------------------------------------------------------

    @FXML
    private void onSignIn() {
        String username = txtUsername == null ? null : txtUsername.getText();
        String password = txtPassword == null ? null : txtPassword.getText();
        UserRole role = Labels.roleOf(cmbRole == null ? null : cmbRole.getValue());

        hideError();
        if (btnSignIn != null) {
            btnSignIn.setDisable(true);
        }
        try {
            AppUser user = authService.login(username, password, role);
            openMainLayout();
            System.out.println("[SignIn] Συνδέθηκε: " + user);
        } catch (RuntimeException error) {
            showError(ErrorTranslator.toUserMessage(error));
        } finally {
            if (btnSignIn != null) {
                btnSignIn.setDisable(false);
            }
        }
    }

    @FXML
    private void onForgotPassword() {
        FxDialogs.info("Επαναφορά κωδικού",
                "Η επαναφορά κωδικού γίνεται από τον διαχειριστή του συστήματος.\n\n"
                        + "Οι λογαριασμοί των seed δεδομένων ενεργοποιούνται με την πρώτη επιτυχημένη "
                        + "σύνδεση: το placeholder hash αντικαθίσταται με πραγματικό hash του κωδικού "
                        + "που πληκτρολογήσατε.");
    }

    private void applyPreset(UserRole role, String username) {
        if (cmbRole != null) {
            cmbRole.getSelectionModel().select(Labels.role(role));
        }
        if (txtUsername != null) {
            txtUsername.setText(username);
        }
        if (txtPassword != null) {
            txtPassword.requestFocus();
        }
        hideError();
    }

    private void updateRoleHint() {
        if (lblRoleHint == null) {
            return;
        }
        UserRole role = Labels.roleOf(cmbRole == null ? null : cmbRole.getValue());
        if (role == null) {
            lblRoleHint.setText("");
            return;
        }
        lblRoleHint.setText(switch (role) {
            case ADMIN -> "Πλήρης πρόσβαση: διαχείριση καταλόγου, εγκρίσεις και audit log.";
            case LAB_MANAGER -> "Διαχείριση αποθέματος της αίθουσας ευθύνης και εγκρίσεις αιτήσεων.";
            case PROFESSOR -> "Υποβολή αιτήσεων και αναζήτηση αποθέματος.";
        });
    }

    private void openMainLayout() {
        if (scrSignIn == null || scrSignIn.getScene() == null) {
            return;
        }
        try {
            // Το MainLayout.fxml δηλώνει fx:controller — δεν ορίζουμε controller εδώ.
            FXMLLoader loader = new FXMLLoader(SignInController.class.getResource("/fxml/MainLayout.fxml"));
            Parent root = loader.load();

            Scene scene = new Scene(root, 1440, 900);
            var css = SignInController.class.getResource(STYLESHEET);
            if (css != null) {
                scene.getStylesheets().add(css.toExternalForm());
            }

            Stage stage = (Stage) scrSignIn.getScene().getWindow();
            stage.setTitle("CompView");
            stage.setScene(scene);
            stage.show();
        } catch (IOException error) {
            showError("Δεν ήταν δυνατή η φόρτωση του κύριου παραθύρου (MainLayout.fxml).");
        }
    }

    // ------------------------------------------------------------------

    private void showError(String message) {
        if (lblErrorMessage == null) {
            FxDialogs.error("Σύνδεση", message);
            return;
        }
        lblErrorMessage.setText(message);
        lblErrorMessage.setVisible(true);
        lblErrorMessage.setManaged(true);
    }

    private void hideError() {
        if (lblErrorMessage == null) {
            return;
        }
        lblErrorMessage.setText("");
        lblErrorMessage.setVisible(false);
        lblErrorMessage.setManaged(false);
    }

    private static void wire(Button button, Runnable action) {
        if (button != null) {
            button.setOnAction(event -> action.run());
        }
    }
}
