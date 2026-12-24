package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.RedListeCekanja;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.service.ListaCekanjaService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.SmjestajService;
import ba.sczenica.esekretar.service.SobaService;
import ba.sczenica.esekretar.service.ValidacijaException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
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
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.stage.Window;

/**
 * Zaduženje sobe za jednog, već poznatog studenta. Ima dva ulaza:
 * <ul>
 *   <li>{@link #primiSaListe}: "Primi sa liste čekanja" (D05-05), prijem i zaduženje u jednoj transakciji;</li>
 *   <li>{@link #zaduzi}: "Zaduži sobu" s kartice studenta (N-03 na kartici, Z-01).</li>
 * </ul>
 * Nudi aktivne sobe sa slobodnim mjestom koje su prazne ili u kojima stanuje isti spol. Greške servisa ostaju
 * u dijalogu.
 * (Dijalog D06-03 radi obrnuto: soba je poznata, bira se student.)
 */
public class ZaduzenjeStudentaDijalogController {

    private static final String[] RIMSKI = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"};

    /** Šta dugme snima; baca ValidacijaException ili PoslovnoPraviloException. */
    @FunctionalInterface
    interface Snimanje {
        void snimi(Long sobaId, LocalDate datum, String brojKartice, String napomena);
    }

    /** Sve što se razlikuje između "Primi" i "Zaduži sobu". */
    private record Postavke(String naslov, String dugme, Spol spol, String brojKartice, String statusTekst,
                            String bezSoba, AkademskaGodina godina, BigDecimal cijena, List<PopunjenostSobe> sobe,
                            Snimanje snimanje) {
    }

    private Postavke postavke;

    @FXML private DialogPane dialogPane;
    @FXML private ComboBox<PopunjenostSobe> sobaPolje;
    @FXML private Label sobeNapomena;
    @FXML private DatePicker datumPolje;
    @FXML private Label periodLabel;
    @FXML private TextField karticaPolje;
    @FXML private TextField napomenaPolje;
    @FXML private Label infoLabel;
    @FXML private Label greskaLabel;
    @FXML private ButtonType snimiTip;

    /**
     * "Primi" s liste čekanja (D05-05).
     *
     * @param cijena mjesečna cijena AG ili null ako još nije unesena
     * @return true ako je student primljen i zadužen
     */
    public static boolean primiSaListe(Window vlasnik, ListaCekanjaService listaService, RedListeCekanja red,
                                       AkademskaGodina godina, BigDecimal cijena) {
        String ostaje = red.spol() == Spol.M ? "student ostaje" : "studentica ostaje";
        return prikazi(vlasnik, new Postavke(
                "Primi sa liste čekanja · " + red.getPunoIme() + " (" + red.spol().getOznaka() + ", rang "
                        + red.rang() + ")",
                "Primi i zaduži sobu", red.spol(), red.brojKartice(),
                "Status: lista čekanja → primljen (primljen naknadno). Prijem i zaduženje sobe se snimaju zajedno: "
                        + "ako zaduženje ne uspije, " + ostaje + " na listi.",
                (red.spol() == Spol.M ? "Student" : "Studentica") + " ostaje na listi dok se mjesto ne oslobodi.",
                godina, cijena, listaService.getSlobodneSobe(red.spol()),
                (soba, datum, kartica, napomena) -> listaService.primi(red.prijavaId(), soba, datum, kartica,
                        napomena)));
    }

    /**
     * "Zaduži sobu" s kartice studenta, za prijavu PRIJAVLJEN ili PRIMLJEN bez sobe.
     *
     * @return true ako je student zadužen
     */
    public static boolean zaduzi(Window vlasnik, SmjestajService smjestajService, SobaService sobaService,
                                 Long prijavaId, String punoIme, Spol spol, StatusPrijave status, String brojKartice,
                                 AkademskaGodina godina, BigDecimal cijena) {
        return prikazi(vlasnik, new Postavke(
                "Zaduženje sobe · " + punoIme + " (" + spol.getOznaka() + ")",
                "Zaduži sobu", spol, brojKartice,
                status == StatusPrijave.PRIJAVLJEN ? "Status: prijavljen → primljen." : "Status ostaje primljen.",
                "Zadužiti se može kad se mjesto oslobodi ili preko premještaja.",
                godina, cijena, sobaService.getSlobodneSobe(spol),
                (soba, datum, kartica, napomena) -> smjestajService.zaduzi(prijavaId, soba, datum, kartica,
                        napomena)));
    }

    private static boolean prikazi(Window vlasnik, Postavke p) {
        FXMLLoader loader = new FXMLLoader(ZaduzenjeStudentaDijalogController.class
                .getResource("/view/zaduzenje-studenta-dijalog.fxml"));
        DialogPane pane;
        try {
            pane = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ZaduzenjeStudentaDijalogController c = loader.getController();
        c.postavi(p);

        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(vlasnik);
        d.setTitle(p.dugme());
        d.setDialogPane(pane);
        return d.showAndWait().filter(b -> b == c.snimiTip).isPresent();
    }

    @FXML
    private void initialize() {
        UnosFormat.postaviDatum(datumPolje);
        datumPolje.setPromptText("dd.mm.gggg.");
        datumPolje.valueProperty().addListener((o, s, n) -> osvjeziInfo(n));
        sobaPolje.setCellFactory(l -> new SobaCell(null));
        // Vlastita button cell ne prikazuje promptText ComboBox-a, pa ga prikazuje sama.
        sobaPolje.setButtonCell(new SobaCell(sobaPolje.getPromptText()));
        ProzorDijaloga.pratiPoruke(dialogPane, greskaLabel);
        sakrijGresku();

        Button snimi = (Button) dialogPane.lookupButton(snimiTip);
        snimi.setDefaultButton(true);
        snimi.addEventFilter(ActionEvent.ACTION, e -> {
            if (!snimi()) {
                e.consume();
            }
        });
    }

    private void postavi(Postavke p) {
        this.postavke = p;
        dialogPane.setHeaderText(p.naslov());
        ((Button) dialogPane.lookupButton(snimiTip)).setText(p.dugme());

        sobaPolje.getItems().setAll(p.sobe());
        String oznaka = p.spol().getOznaka();
        sobeNapomena.setText(p.sobe().isEmpty()
                ? "Nema slobodnog mjesta u praznoj sobi ni u sobi sa stanarima spola " + oznaka + ". " + p.bezSoba()
                : "Sobe sa slobodnim mjestom koje su prazne ili u kojima stanuju studenti spola " + oznaka + ".");
        if (p.sobe().size() == 1) {
            sobaPolje.setValue(p.sobe().getFirst());
        }

        AkademskaGodina g = p.godina();
        periodLabel.setText("U periodu AG: " + UnosFormat.datum(g.getDatumOd()) + " – "
                + UnosFormat.datum(g.getDatumDo()));
        LocalDate danas = LocalDate.now();
        boolean vanAg = danas.isBefore(g.getDatumOd()) || danas.isAfter(g.getDatumDo());
        datumPolje.setValue(vanAg ? g.getDatumOd() : danas);
        karticaPolje.setText(p.brojKartice() == null ? "" : p.brojKartice());
        osvjeziInfo(datumPolje.getValue());
    }

    private void osvjeziInfo(LocalDate datum) {
        if (postavke == null) {
            return;
        }
        String tekst = postavke.statusTekst();
        if (datum != null) {
            String mjesec = RIMSKI[datum.getMonthValue() - 1];
            tekst += postavke.cijena() != null
                    ? " Plaćanje kreće od " + mjesec + ", " + UnosFormat.km(postavke.cijena()) + " mjesečno."
                    : " Plaćanje kreće od " + mjesec + "; cijena AG još nije unesena.";
        }
        infoLabel.setText(tekst);
    }

    private boolean snimi() {
        PopunjenostSobe soba = sobaPolje.getValue();
        if (soba == null) {
            prikaziGresku("Izaberite sobu.");
            return false;
        }
        LocalDate datum = UnosFormat.datumIz(datumPolje);
        if (datum == null) {
            prikaziGresku("Upišite ispravan datum zaduženja (npr. 18.11.2026.).");
            return false;
        }
        try {
            postavke.snimanje().snimi(soba.soba().getId(), datum, karticaPolje.getText(), napomenaPolje.getText());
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

    private void sakrijGresku() {
        greskaLabel.setManaged(false);
        greskaLabel.setVisible(false);
    }

    /** "20 · 2. sprat, stanari Ž · 2/3, slobodno 1" (prazna soba bez dijela o stanarima). */
    static String opisSobe(PopunjenostSobe p) {
        Soba s = p.soba();
        String stanari = p.spolStanara() == null ? "" : ", stanari " + p.spolStanara().getOznaka();
        return s.getBroj() + " · " + Soba.nazivSprata(s.getSprat()) + stanari + " · "
                + p.zauzeto() + "/" + s.getKapacitet() + ", slobodno " + p.slobodno();
    }

    private static final class SobaCell extends ListCell<PopunjenostSobe> {
        private final String prazanTekst;

        SobaCell(String prazanTekst) {
            this.prazanTekst = prazanTekst;
        }

        @Override
        protected void updateItem(PopunjenostSobe p, boolean prazno) {
            super.updateItem(p, prazno);
            setText(prazno || p == null ? prazanTekst : opisSobe(p));
        }
    }
}
