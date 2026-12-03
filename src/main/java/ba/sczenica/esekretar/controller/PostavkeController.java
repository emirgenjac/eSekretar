package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.model.Tema;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.PostavkeService;
import ba.sczenica.esekretar.service.ValidacijaException;
import java.io.File;
import java.util.Objects;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;

/** Ekran postavki (FR-20). Zove samo PostavkeService. */
public class PostavkeController {

    private final PostavkeService postavke;
    private final AppContext appContext;
    private Runnable onSacuvano = () -> { };
    private boolean punjenje;

    @FXML
    private TextField txtNaziv;
    @FXML
    private TextField txtAdresa;
    @FXML
    private TextField txtMysqldump;
    @FXML
    private TextField txtFolder;
    @FXML
    private TextField txtInterval;
    @FXML
    private TextField txtUpozorenje;
    @FXML
    private RadioButton rbSvijetla;
    @FXML
    private RadioButton rbTamna;
    @FXML
    private Label lblPoruka;

    public PostavkeController(AppContext appContext) {
        this.appContext = appContext;
        this.postavke = appContext.postavkeService();
    }

    public void setOnSacuvano(Runnable onSacuvano) {
        this.onSacuvano = Objects.requireNonNull(onSacuvano);
    }

    @FXML
    private void initialize() {
        ucitaj();
    }

    @FXML
    private void onSacuvaj() {
        try {
            postavke.sacuvaj(txtNaziv.getText(), txtAdresa.getText(), txtMysqldump.getText(), txtFolder.getText(),
                    txtInterval.getText(), txtUpozorenje.getText());
            poruka("Postavke su sačuvane.", true);
            onSacuvano.run();
        } catch (ValidacijaException | PoslovnoPraviloException ex) {
            poruka(ex.getMessage(), false);
        }
    }

    @FXML
    private void onOtkazi() {
        ucitaj();
        appContext.navigator().primijeniTemu(postavke.trenutnaTema());
        poruka("Vraćene su sačuvane postavke.", true);
    }

    @FXML
    private void onTema() {
        if (punjenje) {
            return;
        }
        Tema tema = rbTamna.isSelected() ? Tema.TAMNA : Tema.SVIJETLA;
        boolean sacuvano = postavke.promijeniTemu(tema);
        appContext.navigator().primijeniTemu(tema);
        if (!sacuvano) {
            poruka("Tema vrijedi do gašenja aplikacije. Prijavite se da se zapamti.", false);
        }
    }

    @FXML
    private void onMysqldump() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("mysqldump");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("mysqldump", "*.exe", "*.*"));
        File fajl = chooser.showOpenDialog(txtMysqldump.getScene() == null ? null : txtMysqldump.getScene().getWindow());
        if (fajl != null) {
            txtMysqldump.setText(fajl.getAbsolutePath());
        }
    }

    @FXML
    private void onFolder() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Folder backupa");
        File folder = chooser.showDialog(txtFolder.getScene() == null ? null : txtFolder.getScene().getWindow());
        if (folder != null) {
            txtFolder.setText(folder.getAbsolutePath());
        }
    }

    private void ucitaj() {
        punjenje = true;
        PostavkeService.PostavkeEkran ekran = postavke.ucitaj();
        txtNaziv.setText(prazno(ekran.naziv()));
        txtAdresa.setText(prazno(ekran.adresa()));
        txtMysqldump.setText(prazno(ekran.mysqldump()));
        txtFolder.setText(prazno(ekran.folder()));
        txtInterval.setText(ekran.intervalDana() == 0 ? "" : Integer.toString(ekran.intervalDana()));
        txtUpozorenje.setText(ekran.upozorenjeDana() == 0 ? "" : Integer.toString(ekran.upozorenjeDana()));
        if (postavke.trenutnaTema() == Tema.TAMNA) {
            rbTamna.setSelected(true);
        } else {
            rbSvijetla.setSelected(true);
        }
        punjenje = false;
        sakrijPoruku();
    }

    private static String prazno(String vrijednost) {
        return vrijednost == null ? "" : vrijednost;
    }

    private void poruka(String tekst, boolean uspjeh) {
        lblPoruka.getStyleClass().remove("uspjeh");
        if (!lblPoruka.getStyleClass().contains("poruka")) {
            lblPoruka.getStyleClass().add("poruka");
        }
        if (uspjeh) {
            lblPoruka.getStyleClass().add("uspjeh");
        }
        lblPoruka.setText(tekst);
        lblPoruka.setManaged(true);
        lblPoruka.setVisible(true);
    }

    private void sakrijPoruku() {
        lblPoruka.setManaged(false);
        lblPoruka.setVisible(false);
    }
}
