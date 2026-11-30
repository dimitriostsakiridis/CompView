module com.example.compview {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.naming;

    requires org.kordamp.ikonli.javafx;

    requires jakarta.persistence;
    requires org.hibernate.orm.core;

    // JDBC (SQLException/SQLState για το ErrorTranslator), logging και Preferences
    // (αποθήκευση ερωτημάτων του DynSearchReports).
    requires java.sql;
    requires java.logging;
    requires java.prefs;

    opens com.example.compview to javafx.fxml;
    opens com.example.compview.controllers to javafx.fxml;

    // Hibernate instantiates the entities reflectively (no-arg constructors,
    // field access), so the model package must be opened to its module.
    opens com.example.compview.model to org.hibernate.orm.core;

    exports com.example.compview;
    exports com.example.compview.model;

    // Το επίπεδο πρόσβασης δεδομένων και οι βοηθοί του UI.
    exports com.example.compview.dto;
    exports com.example.compview.service;
    exports com.example.compview.util;
    exports com.example.compview.ui;
}
