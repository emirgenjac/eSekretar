package ba.sczenica.esekretar.ui;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.model.Korisnik;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.ValidacijaException;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/** Ekran prijave. Glavni prozor se otvara tek nakon uspješne prijave. */
public class LoginController {

    private final AppContext appContext;

    @FXML
    private Label lblGreska;
    @FXML
    private VBox panelPrijava;
    @FXML
    private VBox panelNovaLozinka;
    @FXML
    private Label lblNovaLozinka;
    @FXML
    private TextField txtEmail;
    @FXML
    private PasswordField txtLozinka;
    @FXML
    private PasswordField txtNova;
    @FXML
    private PasswordField txtPonovo;
    @FXML
    private Button btnPrijava;
    @FXML
    private Button btnSacuvaj;

    public LoginController(AppContext appContext) {
        this.appContext = appContext;
    }

    @FXML
    private void initialize() {
        prikaziPrijavu();
        txtEmail.requestFocus();
    }

    @FXML
    private void onPrijava() {
        sakrijGresku();
        try {
            Korisnik korisnik = appContext.authService().prijavi(txtEmail.getText(), txtLozinka.getText());
            appContext.navigator().primijeniTemu(korisnik.getTema());
            if (korisnik.isMoraPromijenitiLozinku()) {
                prikaziNovuLozinku(korisnik);
            } else {
                appContext.navigator().showMain();
            }
        } catch (ValidacijaException | PoslovnoPraviloException ex) {
            txtLozinka.clear();
            prikaziGresku(ex.getMessage());
        }
    }

    @FXML
    private void onNovaLozinka() {
        sakrijGresku();
        try {
            appContext.authService().promijeniLozinku(txtNova.getText(), txtPonovo.getText());
            appContext.navigator().showMain();
        } catch (ValidacijaException | PoslovnoPraviloException ex) {
            prikaziGresku(ex.getMessage());
        }
    }

    @FXML
    private void onOdustani() {
        appContext.authService().odjavi();
        txtLozinka.clear();
        txtNova.clear();
        txtPonovo.clear();
        prikaziPrijavu();
    }

    private void prikaziPrijavu() {
        panelPrijava.setVisible(true);
        panelPrijava.setManaged(true);
        panelNovaLozinka.setVisible(false);
        panelNovaLozinka.setManaged(false);
        btnPrijava.setDefaultButton(true);
        btnSacuvaj.setDefaultButton(false);
        sakrijGresku();
    }

    private void prikaziNovuLozinku(Korisnik korisnik) {
        panelPrijava.setVisible(false);
        panelPrijava.setManaged(false);
        panelNovaLozinka.setVisible(true);
        panelNovaLozinka.setManaged(true);
        btnPrijava.setDefaultButton(false);
        btnSacuvaj.setDefaultButton(true);
        lblNovaLozinka.setText("Prijavljeni ste kao " + korisnik.getPrikaznoIme()
                + ". Prije nastavka postavite novu lozinku (najmanje 8 znakova).");
        txtNova.requestFocus();
    }

    private void prikaziGresku(String poruka) {
        lblGreska.setText(poruka);
        lblGreska.setVisible(true);
        lblGreska.setManaged(true);
    }

    private void sakrijGresku() {
        lblGreska.setText("");
        lblGreska.setVisible(false);
        lblGreska.setManaged(false);
    }
}
