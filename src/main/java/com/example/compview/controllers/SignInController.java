package com.example.compview.controllers;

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

/**
 * Controller του {@code SignIn.fxml} (root: {@code StackPane scrSignIn}).
 * Το «Sign In» αντικαθιστά τη σκηνή του ίδιου Stage με το {@code MainLayout.fxml}.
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

    @FXML
    private void initialize() {
        if (btnSignIn != null) {
            btnSignIn.setDefaultButton(true);
            btnSignIn.setOnAction(event -> onSignIn());
        }
        if (lnkForgotPassword != null) {
            lnkForgotPassword.setOnAction(event -> onForgotPassword());
        }
        wire(btnRoleProfessor, this::onRolePreset);
        wire(btnRoleLabManager, this::onRolePreset);
        wire(btnRoleAdmin, this::onRolePreset);
    }

    @FXML
    private void onSignIn() {
        System.out.println("[SignIn] onSignIn()");
        try {
            // Το MainLayout.fxml δηλώνει fx:controller — δεν ορίζουμε controller εδώ.
            FXMLLoader loader = new FXMLLoader(SignInController.class.getResource("/fxml/MainLayout.fxml"));
            Parent root = loader.load();

            Scene scene = new Scene(root, 1440, 900);
            var css = SignInController.class.getResource("/css/styles.css");
            if (css != null) {
                scene.getStylesheets().add(css.toExternalForm());
            }

            Stage stage = (Stage) scrSignIn.getScene().getWindow();
            stage.setScene(scene);
            stage.show();
        } catch (IOException e) {
            System.err.println("[SignIn] Αποτυχία φόρτωσης του MainLayout.fxml");
            e.printStackTrace();
        }
    }

    @FXML
    private void onForgotPassword() {
        System.out.println("[SignIn] onForgotPassword()");
    }

    @FXML
    private void onRolePreset() {
        System.out.println("[SignIn] onRolePreset()");
    }

    private static void wire(Button button, Runnable action) {
        if (button != null) {
            button.setOnAction(event -> action.run());
        }
    }
}
