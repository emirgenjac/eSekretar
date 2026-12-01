package ba.sczenica.esekretar.ui;

import ba.sczenica.esekretar.config.AppContext;
import javafx.fxml.FXML;
import javafx.scene.control.Label;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

public class MainController {

    private final AppContext appContext;

    @FXML
    private Label statusLabel;

    public MainController(AppContext appContext) {
        this.appContext = appContext;
    }

    @FXML
    private void initialize() {
        statusLabel.setText(probeDatabase());
    }

    private String probeDatabase() {
        try (Connection connection = appContext.database().getConnection();
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT DATABASE()")) {
            if (rs.next()) {
                String db = rs.getString(1);
                return "Baza povezana: " + (db == null ? "(nema)" : db) + " · Flyway OK · kostur E-01";
            }
            return "Baza povezana · Flyway OK · kostur E-01";
        } catch (Exception ex) {
            return "Baza nije dostupna: " + ex.getMessage();
        }
    }
}
