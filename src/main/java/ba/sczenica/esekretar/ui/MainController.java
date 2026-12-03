package ba.sczenica.esekretar.ui;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.controller.AkademskeGodineController;
import ba.sczenica.esekretar.controller.GlobalnaPretraga;
import ba.sczenica.esekretar.controller.StudentFormaController;
import ba.sczenica.esekretar.controller.StudentiController;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;

/**
 * Glavni prozor: navigacija i jedan ekran u sredini. Ekrani ne znaju jedan za drugog;
 * ovdje se spajaju preko callbackova (npr. lista studenata -> kartica studenta).
 */
public class MainController {

    private final AppContext appContext;
    private Long aktivnaGodinaId;

    @FXML
    private StackPane sadrzaj;
    @FXML
    private Label statusLabel;
    @FXML
    private Label lblGodina;
    @FXML
    private TextField txtPretraga;
    @FXML
    private Button navStudenti;
    @FXML
    private Button navGodine;
    @FXML
    private Button navKorisnici;
    @FXML
    private Button btnOdjava;

    public MainController(AppContext appContext) {
        this.appContext = appContext;
    }

    @FXML
    private void initialize() {
        boolean prijava = appContext.config().prijavaUkljucena();
        btnOdjava.setVisible(prijava);
        btnOdjava.setManaged(prijava);
        statusLabel.setText(probeDatabase());
        osvjeziGodinu();
        new GlobalnaPretraga(txtPretraga, appContext.studentService(), () -> aktivnaGodinaId,
                this::prikaziStudenta);
        prikaziStudente();
    }

    @FXML
    private void onStudenti() {
        prikaziStudente();
    }

    @FXML
    private void onOdjava() {
        appContext.authService().odjavi();
        appContext.navigator().showLogin();
    }

    @FXML
    private void onGodine() {
        AkademskeGodineController c = prikazi("/view/akademske-godine.fxml", navGodine);
        c.setOnAktivnaPromijenjena(this::osvjeziGodinu);
    }

    @FXML
    private void onKorisnici() {
        prikazi("/view/korisnici.fxml", navKorisnici);
    }

    private void prikaziStudente() {
        StudentiController c = prikazi("/view/studenti.fxml", navStudenti);
        c.setOnOtvori(this::prikaziStudenta);
    }

    private void prikaziStudenta(Long studentId) {
        StudentFormaController c = prikazi("/view/student-forma.fxml", navStudenti);
        c.setOnNazad(this::prikaziStudente);
        c.otvori(studentId);
    }

    private <T> T prikazi(String fxml, Button nav) {
        FXMLLoader loader = new FXMLLoader(getClass().getResource(fxml));
        loader.setControllerFactory(appContext.controllerFactory());
        Parent ekran;
        try {
            ekran = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Ne mogu učitati ekran " + fxml, e);
        }
        sadrzaj.getChildren().setAll(ekran);
        for (Button stavka : List.of(navStudenti, navGodine, navKorisnici)) {
            stavka.getStyleClass().remove("nav-aktivan");
        }
        nav.getStyleClass().add("nav-aktivan");
        return loader.getController();
    }

    private void osvjeziGodinu() {
        try {
            var aktivna = appContext.akademskaGodinaService().getAktivna();
            aktivnaGodinaId = aktivna.getId();
            lblGodina.setText("Akademska godina " + aktivna.getNaziv());
        } catch (PoslovnoPraviloException e) {
            aktivnaGodinaId = null;
            lblGodina.setText("Nema aktivne akademske godine");
        }
    }

    private String probeDatabase() {
        try (Connection connection = appContext.database().getConnection();
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT DATABASE()")) {
            String db = rs.next() ? rs.getString(1) : null;
            return "Baza povezana: " + (db == null ? "(nema)" : db);
        } catch (Exception ex) {
            return "Baza nije dostupna: " + ex.getMessage();
        }
    }
}
