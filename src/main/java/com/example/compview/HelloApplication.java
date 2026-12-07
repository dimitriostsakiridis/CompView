package com.example.compview;

import com.example.compview.controllers.SignInController;
import com.example.compview.util.HibernateUtil;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class HelloApplication extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        // Προθέρμανση του Hibernate (hibernate.cfg.xml + αρχικό connection) σε daemon
        // thread, ώστε το πρώτο Sign In να μην περιμένει το boot του SessionFactory.
        Thread warmup = new Thread(() -> {
            try {
                HibernateUtil.getSessionFactory();
                System.out.println("[Startup] Το Hibernate SessionFactory είναι έτοιμο.");
            } catch (RuntimeException error) {
                System.err.println("[Startup] Η βάση δεν είναι διαθέσιμη: " + error.getMessage());
            }
        }, "compview-hibernate-warmup");
        warmup.setDaemon(true);
        warmup.start();

        // Εκκίνηση από το SignIn. Το SignIn.fxml δεν δηλώνει fx:controller,
        // οπότε ο controller ορίζεται προγραμματιστικά πριν το load().
        FXMLLoader fxmlLoader = new FXMLLoader(HelloApplication.class.getResource("/fxml/SignIn.fxml"));
        fxmlLoader.setController(new SignInController());
        Scene scene = new Scene(fxmlLoader.load(), 1440, 900);

        var cssUrl = HelloApplication.class.getResource("/css/styles.css");
        if (cssUrl != null) {
            scene.getStylesheets().add(cssUrl.toExternalForm());
        } else {
            System.err.println("Δεν βρέθηκε το αρχείο CSS!");
        }

        stage.setTitle("CompView");
        stage.setScene(scene);
        stage.show();
    }
}
