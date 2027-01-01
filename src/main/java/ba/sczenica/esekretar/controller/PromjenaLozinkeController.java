package ba.sczenica.esekretar.controller;

import javafx.fxml.FXML;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

/** Forma dijaloga za promjenu vlastite lozinke. Servis zove KorisniciController. */
public class PromjenaLozinkeController {

    @FXML
    private Label lblOpis;
    @FXML
    private Label lblEmail;
    @FXML
    private TextField txtEmail;
    @FXML
    private PasswordField txtTrenutna;
    @FXML
    private PasswordField txtNova;
    @FXML
    private PasswordField txtPonovo;
    @FXML
    private Label lblGreske;

    /** Kad je sesija prazna, dijalog traži e-mail. Inače se mijenja prijavljeni nalog. */
    public void postavi(boolean traziEmail, String opis) {
        lblOpis.setText(opis);
        lblEmail.setVisible(traziEmail);
        lblEmail.setManaged(traziEmail);
        txtEmail.setVisible(traziEmail);
        txtEmail.setManaged(traziEmail);
    }

    /** Prozor se poveća kad se pokaže greška, da dugmad ne ostanu odsječena. */
    void pratiVisinu(DialogPane dijalog) {
        ProzorDijaloga.pratiPoruke(dijalog, lblGreske);
    }

    public String getEmail() {
        return txtEmail.getText();
    }

    public String getTrenutna() {
        return txtTrenutna.getText();
    }

    public String getNova() {
        return txtNova.getText();
    }

    public String getPonovo() {
        return txtPonovo.getText();
    }

    public void prikaziGresku(String poruka) {
        lblGreske.setText(poruka);
        lblGreske.setManaged(true);
        lblGreske.setVisible(true);
    }
}
