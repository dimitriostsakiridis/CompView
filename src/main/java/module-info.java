module com.example.compview {
    requires javafx.controls;
    requires javafx.fxml;

    requires org.kordamp.ikonli.javafx;

    opens com.example.compview to javafx.fxml;
    opens com.example.compview.controllers to javafx.fxml;
    exports com.example.compview;
}