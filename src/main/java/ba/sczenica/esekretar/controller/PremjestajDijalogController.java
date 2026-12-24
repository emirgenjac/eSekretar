package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StanarSobe;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.SmjestajService;
import ba.sczenica.esekretar.service.SobaService;
import ba.sczenica.esekretar.service.ValidacijaException;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.List;

/**
 * Dijalog "Premještaj" (FR-09): nova soba sa slobodnim mjestom (prazna ili sa stanarima istog spola) i datum.
 * Servis u jednoj transakciji razduži staru sobu (PREMJESTAJ) i zaduži novu.
 */
public class PremjestajDijalogController {

    private final SmjestajService smjestajService;
    private StanarSobe stanar;

    @FXML private DialogPane dialogPane;
    @FXML private ComboBox<PopunjenostSobe> sobaPolje;
    @FXML private Label sobeNapomena;
    @FXML private DatePicker datumPolje;
    @FXML private Label datumNapomena;
    @FXML private TextArea napomenaPolje;
    @FXML private Label greskaLabel;
    @FXML private ButtonType premjestiTip;

    public PremjestajDijalogController(SmjestajService smjestajService) {
        this.smjestajService = smjestajService;
    }

    /** @return true ako je student premješten */
    public static boolean prikazi(Window vlasnik, SmjestajService smjestajService, SobaService sobaService,
                                  StanarSobe stanar, Soba trenutna) {
        FXMLLoader loader = new FXMLLoader(PremjestajDijalogController.class
                .getResource("/view/premjestaj-dijalog.fxml"));
        loader.setControllerFactory(k -> new PremjestajDijalogController(smjestajService));
        DialogPane pane;
        try {
            pane = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        PremjestajDijalogController c = loader.getController();
        Spol spol = smjestajService.getSpolStudenta(stanar.prijavaId());
        List<PopunjenostSobe> sobe = sobaService.getSlobodneSobe(spol).stream()
                .filter(p -> !p.soba().getId().equals(trenutna.getId()))
                .toList();
        c.postavi(stanar, trenutna, spol, sobe);

        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(vlasnik);
        d.setTitle("Premještaj");
        d.setDialogPane(pane);
        return d.showAndWait().filter(b -> b == c.premjestiTip).isPresent();
    }

    @FXML
    private void initialize() {
        UnosFormat.postaviDatum(datumPolje);
        datumPolje.setPromptText("dd.mm.gggg.");
        UnosFormat.bezBuducihDana(datumPolje);
        sobaPolje.setConverter(new StringConverter<>() {
            @Override
            public String toString(PopunjenostSobe p) {
                if (p == null) {
                    return "";
                }
                Soba s = p.soba();
                String stanari = p.zauzeto() == 0 ? "prazna" : "stanari " + p.spolStanara().getOznaka();
                return "Soba " + s.getBroj() + " · " + Soba.nazivSprata(s.getSprat()) + " · " + stanari + " · "
                        + p.zauzeto() + "/" + s.getKapacitet() + " (" + p.slobodno() + " slobodno)";
            }

            @Override
            public PopunjenostSobe fromString(String s) {
                return null;
            }
        });
        ProzorDijaloga.pratiPoruke(dialogPane, greskaLabel);
        greskaLabel.setManaged(false);
        greskaLabel.setVisible(false);

        Button premjesti = (Button) dialogPane.lookupButton(premjestiTip);
        premjesti.setDefaultButton(true);
        premjesti.addEventFilter(ActionEvent.ACTION, e -> {
            if (!premjesti()) {
                e.consume();
            }
        });
    }

    private void postavi(StanarSobe stanar, Soba trenutna, Spol spol, List<PopunjenostSobe> sobe) {
        this.stanar = stanar;
        dialogPane.setHeaderText("Premještaj — " + stanar.getPunoIme() + ", iz sobe " + trenutna.getBroj());
        sobaPolje.getItems().setAll(sobe);
        sobeNapomena.setText(sobe.isEmpty()
                ? "Nema druge sobe sa slobodnim mjestom koja je prazna ili u kojoj stanuju studenti spola "
                        + spol.getOznaka() + "."
                : "Samo aktivne sobe sa slobodnim mjestom koje su prazne ili u kojima stanuju studenti spola "
                        + spol.getOznaka() + ".");
        datumNapomena.setText("Ne može biti prije zaduženja (" + UnosFormat.datum(stanar.datumZaduzenja())
                + ") ni poslije današnjeg dana.");
        LocalDate danas = LocalDate.now();
        datumPolje.setValue(danas.isBefore(stanar.datumZaduzenja()) ? stanar.datumZaduzenja() : danas);
    }

    private boolean premjesti() {
        PopunjenostSobe nova = sobaPolje.getValue();
        if (nova == null) {
            prikaziGresku("Izaberite novu sobu.");
            return false;
        }
        LocalDate datum = UnosFormat.datumIz(datumPolje);
        if (datum == null) {
            prikaziGresku("Upišite ispravan datum premještaja (npr. 18.11.2026.).");
            return false;
        }
        try {
            smjestajService.premjesti(stanar.prijavaId(), nova.soba().getId(), datum, napomenaPolje.getText());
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
