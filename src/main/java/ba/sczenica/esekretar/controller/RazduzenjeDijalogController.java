package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.MjesecUplate;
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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Dijalog "Razduženje — student, soba N" (mockup D06-04, FR-09). Razlozi: napustio dom (ISELJENJE), kraj AG,
 * ostalo; premještaj ima svoj dijalog. Ako student ima dug, dijalog upozori (N-04), ali razduženje ostaje moguće.
 * Ako student ima uplate za mjesece poslije datuma razduženja, dijalog upozori da će to biti preplata za povrat;
 * ako upozorenje za taj datum još nije bilo prikazano, prvi klik na "Razduži" samo ga prikaže (bug 10).
 */
public class RazduzenjeDijalogController {

    private final SmjestajService smjestajService;
    private final UplataService uplataService;
    private StanarSobe stanar;
    /** Datum za koji je upozorenje o preplati prikazano (null = nije prikazano). */
    private LocalDate povratPrikazanZa;

    @FXML private DialogPane dialogPane;
    @FXML private DatePicker datumPolje;
    @FXML private Label datumNapomena;
    @FXML private Label dugLabel;
    @FXML private Label povratLabel;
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
        UnosFormat.postaviDatum(datumPolje);
        datumPolje.setPromptText("dd.mm.gggg.");
        UnosFormat.bezBuducihDana(datumPolje);
        iseljenjeRadio.setUserData(RazlogRazduzenja.ISELJENJE);
        krajAgRadio.setUserData(RazlogRazduzenja.KRAJ_GODINE);
        ostaloRadio.setUserData(RazlogRazduzenja.OSTALO);
        ProzorDijaloga.pratiPoruke(dialogPane, greskaLabel, dugLabel, povratLabel);
        greskaLabel.setManaged(false);
        greskaLabel.setVisible(false);
        dugLabel.setManaged(false);
        dugLabel.setVisible(false);
        povratLabel.setManaged(false);
        povratLabel.setVisible(false);
        datumPolje.valueProperty().addListener((o, stari, novi) -> osvjeziPovrat());
        datumPolje.getEditor().textProperty().addListener((o, stari, novi) -> osvjeziPovrat());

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
                + UnosFormat.datum(stanar.datumZaduzenja()) + ") ni poslije današnjeg dana.");
        LocalDate danas = LocalDate.now();
        datumPolje.setValue(danas.isBefore(stanar.datumZaduzenja()) ? stanar.datumZaduzenja() : danas);
        prikaziDug();
        osvjeziPovrat();
    }

    /** Upozorenje o uplatama za mjesece poslije datuma razduženja (bug 10); prati izmjenu datuma. */
    private void osvjeziPovrat() {
        if (stanar == null) {
            return;
        }
        LocalDate datum;
        try {
            datum = UnosFormat.datumIz(datumPolje);
        } catch (RuntimeException e) {
            datum = null;
        }
        List<MjesecUplate> uplate = datum == null ? List.of() : uplatePoslije(datum);
        if (uplate.isEmpty()) {
            povratLabel.setManaged(false);
            povratLabel.setVisible(false);
            povratPrikazanZa = null;
            return;
        }
        BigDecimal zbir = uplate.stream().map(MjesecUplate::uplaceno).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<Integer> mjeseci = uplate.stream().map(MjesecUplate::broj).toList();
        povratLabel.setText("Student ima " + (mjeseci.size() == 1 ? "uplatu za " : "uplate za ")
                + Mjeseci.lista(mjeseci) + " (" + UnosFormat.km(zbir) + "), a to je poslije razduženja. "
                + "Taj novac treba vratiti studentu; dok se uplata ne obriše, vidi se kao preplata u "
                + "Uplate → Matrica i Dugovanja.");
        povratLabel.setManaged(true);
        povratLabel.setVisible(true);
        povratPrikazanZa = datum;
    }

    private List<MjesecUplate> uplatePoslije(LocalDate datum) {
        try {
            return uplataService.getUplatePoslijeRazduzenja(stanar.prijavaId(), datum);
        } catch (PoslovnoPraviloException e) {
            return List.of();
        }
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
            prikaziGresku("Upišite ispravan datum razduženja (npr. " + UnosFormat.datum(LocalDate.now()) + ").");
            return false;
        }
        if (razlogGrupa.getSelectedToggle() == null) {
            prikaziGresku("Izaberite razlog razduženja.");
            return false;
        }
        RazlogRazduzenja razlog = (RazlogRazduzenja) razlogGrupa.getSelectedToggle().getUserData();
        if (!uplatePoslije(datum).isEmpty() && !Objects.equals(datum, povratPrikazanZa)) {
            osvjeziPovrat();
            prikaziGresku("Pogledajte upozorenje o uplatama poslije razduženja, pa kliknite „Razduži“ ponovo.");
            return false;
        }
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
