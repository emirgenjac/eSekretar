package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.SobaService;
import ba.sczenica.esekretar.service.ValidacijaException;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.stage.Window;

import java.io.IOException;
import java.io.UncheckedIOException;

/** Dijalog "Nova soba" / "Uredi sobu" (FR-07). Greške servisa ostaju u dijalogu, dijalog se ne zatvara. */
public class SobaDijalogController {

    private final SobaService sobaService;
    private Soba soba;

    @FXML private DialogPane dialogPane;
    @FXML private TextField brojPolje;
    @FXML private Spinner<Integer> spratPolje;
    @FXML private Spinner<Integer> kapacitetPolje;
    @FXML private ComboBox<TipSobe> tipPolje;
    @FXML private ComboBox<StatusSobe> statusPolje;
    @FXML private TextArea napomenaPolje;
    @FXML private Label greskaLabel;
    @FXML private ButtonType snimiTip;

    public SobaDijalogController(SobaService sobaService) {
        this.sobaService = sobaService;
    }

    /**
     * Otvara dijalog. Ako soba ima id, dijalog je "Uredi", inače "Nova soba".
     *
     * @return true ako je soba snimljena
     */
    public static boolean prikazi(Window vlasnik, SobaService sobaService, Soba soba) {
        FXMLLoader loader = new FXMLLoader(SobaDijalogController.class
                .getResource("/view/soba-dijalog.fxml"));
        loader.setControllerFactory(k -> new SobaDijalogController(sobaService));
        DialogPane pane;
        try {
            pane = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        SobaDijalogController c = loader.getController();
        c.postavi(soba);

        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(vlasnik);
        d.setTitle(soba.getId() == null ? "Nova soba" : "Uredi sobu " + soba.getBroj());
        d.setDialogPane(pane);
        return d.showAndWait().filter(b -> b == c.snimiTip).isPresent();
    }

    @FXML
    private void initialize() {
        spratPolje.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(
                SobaService.MIN_SPRAT, SobaService.MAX_SPRAT, 0));
        kapacitetPolje.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(
                SobaService.MIN_KAPACITET, SobaService.MAX_KAPACITET, 2));
        spratPolje.setEditable(true);
        kapacitetPolje.setEditable(true);
        tipPolje.getItems().setAll(TipSobe.values());
        statusPolje.getItems().setAll(StatusSobe.values());
        greskaLabel.setManaged(false);
        greskaLabel.setVisible(false);

        Button snimi = (Button) dialogPane.lookupButton(snimiTip);
        snimi.setDefaultButton(true);
        snimi.addEventFilter(ActionEvent.ACTION, e -> {
            if (!snimi()) {
                e.consume();
            }
        });
    }

    private void postavi(Soba s) {
        this.soba = s;
        dialogPane.setHeaderText(s.getId() == null ? "Nova soba" : "Soba " + s.getBroj());
        brojPolje.setText(s.getBroj());
        spratPolje.getValueFactory().setValue(s.getSprat());
        kapacitetPolje.getValueFactory().setValue(Math.max(SobaService.MIN_KAPACITET, s.getKapacitet()));
        tipPolje.setValue(s.getTip());
        statusPolje.setValue(s.getStatus() == null ? StatusSobe.AKTIVNA : s.getStatus());
        napomenaPolje.setText(s.getNapomena());
    }

    private boolean snimi() {
        Soba s = soba.kopija();
        s.setBroj(brojPolje.getText());
        try {
            s.setSprat(procitaj(spratPolje, "Sprat"));
            s.setKapacitet(procitaj(kapacitetPolje, "Kapacitet"));
        } catch (ValidacijaException e) {
            prikaziGresku(e.getMessage());
            return false;
        }
        s.setTip(tipPolje.getValue());
        s.setStatus(statusPolje.getValue());
        s.setNapomena(napomenaPolje.getText());
        try {
            if (s.getId() == null) {
                s.setId(sobaService.kreiraj(s));
            } else {
                sobaService.izmijeni(s);
            }
            soba = s;
            return true;
        } catch (ValidacijaException | PoslovnoPraviloException e) {
            prikaziGresku(e.getMessage());
            return false;
        }
    }

    /** Spinner ne preuzima ručno upisanu vrijednost dok ne izgubi fokus, pa je čitamo iz editora. */
    private static int procitaj(Spinner<Integer> sp, String naziv) {
        String tekst = sp.getEditor().getText().strip();
        try {
            return Integer.parseInt(tekst);
        } catch (NumberFormatException e) {
            throw new ValidacijaException(naziv + " mora biti cijeli broj.");
        }
    }

    private void prikaziGresku(String poruka) {
        greskaLabel.setText(poruka);
        greskaLabel.setManaged(true);
        greskaLabel.setVisible(true);
    }
}
