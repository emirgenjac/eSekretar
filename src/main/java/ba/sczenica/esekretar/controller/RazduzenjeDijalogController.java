package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.Mjeseci;
import ba.sczenica.esekretar.model.RazlogRazduzenja;
import ba.sczenica.esekretar.model.StanarSobe;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.SmjestajService;
import ba.sczenica.esekretar.service.UplataService;
import ba.sczenica.esekretar.service.ValidacijaException;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleGroup;
import javafx.stage.Window;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;

/**
 * Dijalog "Razduženje — student, soba N" (mockup D06-04, FR-09). Razlozi: napustio dom (ISELJENJE), kraj AG,
 * ostalo; premještaj ima svoj dijalog. Ako student ima dug, dijalog upozori (N-04), ali razduženje ostaje moguće.
 */
public class RazduzenjeDijalogController {

    private final SmjestajService smjestajService;
    private final UplataService uplataService;
    private StanarSobe stanar;

    @FXML private DialogPane dialogPane;
    @FXML private DatePicker datumPolje;
    @FXML private Label datumNapomena;
    @FXML private Label dugLabel;
    @FXML private ToggleGroup razlogGrupa;
    @FXML private RadioButton iseljenjeRadio;
    @FXML private RadioButton krajAgRadio;
    @FXML private RadioButton ostaloRadio;
    @FXML private TextArea napomenaPolje;
    @FXML private Label greskaLabel;
    @FXML private ButtonType razduziTip;

    public RazduzenjeDijalogController(SmjestajService smjestajService, UplataService uplataService) {
        this.smjestajService = smjestajService;
        this.uplataService = uplataService;
    }

    /** @return true ako je student razdužen */
    public static boolean prikazi(Window vlasnik, SmjestajService smjestajService, UplataService uplataService,
                                  StanarSobe stanar, String brojSobe) {
        FXMLLoader loader = new FXMLLoader(RazduzenjeDijalogController.class
                .getResource("/view/razduzenje-dijalog.fxml"));
        loader.setControllerFactory(k -> new RazduzenjeDijalogController(smjestajService, uplataService));
        DialogPane pane;
        try {
            pane = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        RazduzenjeDijalogController c = loader.getController();
        c.postavi(stanar, brojSobe);

        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(vlasnik);
        d.setTitle("Razduženje");
        d.setDialogPane(pane);
        return d.showAndWait().filter(b -> b == c.razduziTip).isPresent();
    }

    @FXML
    private void initialize() {
        datumPolje.setConverter(UnosFormat.datumConverter());
        datumPolje.setPromptText("dd.mm.gggg.");
        iseljenjeRadio.setUserData(RazlogRazduzenja.ISELJENJE);
        krajAgRadio.setUserData(RazlogRazduzenja.KRAJ_GODINE);
        ostaloRadio.setUserData(RazlogRazduzenja.OSTALO);
        greskaLabel.setManaged(false);
        greskaLabel.setVisible(false);
        dugLabel.setManaged(false);
        dugLabel.setVisible(false);

        Button razduzi = (Button) dialogPane.lookupButton(razduziTip);
        razduzi.getStyleClass().add("dugme-opasno");
        razduzi.addEventFilter(ActionEvent.ACTION, e -> {
            if (!razduzi()) {
                e.consume();
            }
        });
    }

    private void postavi(StanarSobe stanar, String brojSobe) {
        this.stanar = stanar;
        dialogPane.setHeaderText("Razduženje — " + stanar.getPunoIme() + ", soba " + brojSobe);
        datumNapomena.setText("Datum razduženja ne može biti prije zaduženja ("
                + UnosFormat.datum(stanar.datumZaduzenja()) + ").");
        LocalDate danas = LocalDate.now();
        datumPolje.setValue(danas.isBefore(stanar.datumZaduzenja()) ? stanar.datumZaduzenja() : danas);
        prikaziDug();
    }

    /** Upozorenje o dugu (mockup D06-04): razduženje je i dalje moguće, dug ostaje na kartici. */
    private void prikaziDug() {
        KarticaUplata kartica;
        try {
            kartica = uplataService.getKarticaAkoImaSmjestaj(stanar.prijavaId()).orElse(null);
        } catch (PoslovnoPraviloException e) {
            return;
        }
        if (kartica == null || !kartica.isDuznik()) {
            return;
        }
        String mjeseci = kartica.neplaceniMjeseci().isEmpty() ? ""
                : " (" + Mjeseci.lista(kartica.neplaceniMjeseci()) + ")";
        dugLabel.setText("Student ima dug " + UnosFormat.km(kartica.dug()) + mjeseci
                + ". Razduženje je i dalje moguće; dug ostaje na kartici.");
        dugLabel.setManaged(true);
        dugLabel.setVisible(true);
    }

    private boolean razduzi() {
        LocalDate datum = UnosFormat.datumIz(datumPolje);
        if (datum == null) {
            prikaziGresku("Upišite ispravan datum razduženja (npr. 12.02.2027.).");
            return false;
        }
        if (razlogGrupa.getSelectedToggle() == null) {
            prikaziGresku("Izaberite razlog razduženja.");
            return false;
        }
        RazlogRazduzenja razlog = (RazlogRazduzenja) razlogGrupa.getSelectedToggle().getUserData();
        try {
            smjestajService.razduzi(stanar.prijavaId(), datum, razlog, napomenaPolje.getText());
            return true;
        } catch (ValidacijaException | PoslovnoPraviloException e) {
            prikaziGresku(e.getMessage());
            return false;
        }
    }

    private void prikaziGresku(String poruka) {
        greskaLabel.setText(poruka);
        greskaLabel.setManaged(true);
        greskaLabel.setVisible(true);
    }
}
