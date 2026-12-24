package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.KandidatZaSmjestaj;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.service.AkademskaGodinaService;
import ba.sczenica.esekretar.service.CijenaService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.SmjestajService;
import ba.sczenica.esekretar.service.ValidacijaException;
import ba.sczenica.esekretar.ui.AlertUtil;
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
import javafx.scene.control.TextField;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * Dijalog "Zaduženje — soba N" (mockup D06-03, FR-09). Nudi samo prijave aktivne AG koje se mogu zadužiti
 * (PRIJAVLJEN/PRIMLJEN bez aktivnog smještaja). Prazna soba je za oba spola, soba sa stanarima samo za njihov
 * spol. Greške servisa ostaju u dijalogu.
 */
public class ZaduzenjeDijalogController {

    static final String NASLOV = "Zaduženje sobe";
    private static final String[] RIMSKI = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"};

    private final SmjestajService smjestajService;
    private Soba soba;
    private AkademskaGodina godina;
    private BigDecimal cijena;
    private List<KandidatZaSmjestaj> svi = List.of();

    @FXML private DialogPane dialogPane;
    @FXML private TextField pretragaPolje;
    @FXML private ComboBox<KandidatZaSmjestaj> studentPolje;
    @FXML private Label kandidatiNapomena;
    @FXML private DatePicker datumPolje;
    @FXML private Label periodLabel;
    @FXML private TextField karticaPolje;
    @FXML private TextArea napomenaPolje;
    @FXML private Label obavezaLabel;
    @FXML private Label greskaLabel;
    @FXML private ButtonType zaduziTip;

    public ZaduzenjeDijalogController(SmjestajService smjestajService) {
        this.smjestajService = smjestajService;
    }

    /**
     * Otvara dijalog za sobu u aktivnoj AG. Ako nema aktivne AG ili slobodnog mjesta, samo javi poruku.
     *
     * @return true ako je student zadužen
     */
    public static boolean prikazi(Window vlasnik, SmjestajService smjestajService,
                                  AkademskaGodinaService godinaService, CijenaService cijenaService,
                                  PopunjenostSobe soba) {
        if (!soba.imaSlobodnih()) {
            AlertUtil.warn(NASLOV, soba.uUpotrebi()
                    ? "Soba " + soba.soba().getBroj() + " nema slobodnih mjesta."
                    : "Soba " + soba.soba().getBroj() + " nije u upotrebi (" + soba.soba().getStatus() + ").");
            return false;
        }
        AkademskaGodina godina;
        try {
            godina = godinaService.getAktivna();
        } catch (PoslovnoPraviloException e) {
            AlertUtil.error(NASLOV, e.getMessage());
            return false;
        }
        BigDecimal cijena;
        try {
            cijena = cijenaService.getCijena(godina.getId());
        } catch (PoslovnoPraviloException e) {
            cijena = null;
        }

        FXMLLoader loader = new FXMLLoader(ZaduzenjeDijalogController.class
                .getResource("/view/zaduzenje-dijalog.fxml"));
        loader.setControllerFactory(k -> new ZaduzenjeDijalogController(smjestajService));
        DialogPane pane;
        try {
            pane = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ZaduzenjeDijalogController c = loader.getController();
        c.postavi(soba, godina, cijena);

        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(vlasnik);
        d.setTitle(NASLOV);
        d.setDialogPane(pane);
        return d.showAndWait().filter(b -> b == c.zaduziTip).isPresent();
    }

    @FXML
    private void initialize() {
        UnosFormat.postaviDatum(datumPolje);
        datumPolje.setPromptText("dd.mm.gggg.");
        datumPolje.valueProperty().addListener((o, s, n) -> osvjeziObavezu(n));
        pretragaPolje.textProperty().addListener((o, s, n) -> filtriraj(n));
        studentPolje.valueProperty().addListener((o, s, n) ->
                karticaPolje.setText(n == null || n.brojKartice() == null ? "" : n.brojKartice()));
        ProzorDijaloga.pratiPoruke(dialogPane, greskaLabel);
        sakrijGresku();

        Button zaduzi = (Button) dialogPane.lookupButton(zaduziTip);
        zaduzi.setDefaultButton(true);
        zaduzi.addEventFilter(ActionEvent.ACTION, e -> {
            if (!zaduzi()) {
                e.consume();
            }
        });
    }

    private void postavi(PopunjenostSobe p, AkademskaGodina godina, BigDecimal cijena) {
        this.soba = p.soba();
        this.godina = godina;
        this.cijena = cijena;
        boolean prazna = p.zauzeto() == 0;
        String stanari = prazna ? "prazna"
                : p.spolStanara() == null ? "stanari M i Ž" : "stanari " + p.spolStanara().getOznaka();
        dialogPane.setHeaderText("Zaduženje — soba " + soba.getBroj() + " (" + stanari + ", "
                + p.zauzeto() + "/" + soba.getKapacitet() + ")");

        svi = smjestajService.getKandidati(godina.getId(), soba.getId());
        studentPolje.getItems().setAll(svi);
        studentPolje.setConverter(new StringConverter<>() {
            @Override
            public String toString(KandidatZaSmjestaj k) {
                // U praznu sobu mogu oba spola, pa se spol vidi uz ime.
                return k == null ? "" : prazna ? k.getOpis() + " (" + k.spol().getOznaka() + ")" : k.getOpis();
            }

            @Override
            public KandidatZaSmjestaj fromString(String s) {
                return null;
            }
        });
        String ko = prazna ? "Soba je prazna, pa se nude studenti oba spola"
                : p.spolStanara() == null ? "U sobi su stanari oba spola, pa se ne može niko zadužiti"
                : "U sobi stanuju studenti spola " + p.spolStanara().getOznaka() + ", pa se nude samo oni";
        kandidatiNapomena.setText(svi.isEmpty()
                ? "Nema studenata za zaduženje: u AG " + godina.getNaziv() + " nema prijavljenih ni primljenih"
                        + (prazna || p.spolStanara() == null ? "" : " (" + p.spolStanara().getOznaka() + ")")
                        + " bez sobe."
                : "Prijavljeni i primljeni bez sobe u AG " + godina.getNaziv() + ". " + ko + ". "
                        + "Lista čekanja ide preko „Primi“.");

        periodLabel.setText("U periodu AG: " + UnosFormat.datum(godina.getDatumOd()) + " – "
                + UnosFormat.datum(godina.getDatumDo()));
        LocalDate danas = LocalDate.now();
        datumPolje.setValue(danas.isBefore(godina.getDatumOd()) || danas.isAfter(godina.getDatumDo())
                ? godina.getDatumOd() : danas);
        osvjeziObavezu(datumPolje.getValue());
    }

    private void filtriraj(String tekst) {
        String t = tekst == null ? "" : tekst.strip().toLowerCase(Locale.ROOT);
        KandidatZaSmjestaj izabran = studentPolje.getValue();
        List<KandidatZaSmjestaj> filtrirani = t.isEmpty() ? svi
                : svi.stream().filter(k -> k.getOpis().toLowerCase(Locale.ROOT).contains(t)).toList();
        studentPolje.getItems().setAll(filtrirani);
        if (izabran != null && filtrirani.contains(izabran)) {
            studentPolje.setValue(izabran);
        } else if (filtrirani.size() == 1) {
            studentPolje.setValue(filtrirani.getFirst());
        }
    }

    private void osvjeziObavezu(LocalDate datum) {
        if (datum == null || godina == null) {
            obavezaLabel.setText("");
            return;
        }
        String tekst = "Obaveza plaćanja kreće od mjeseca zaduženja (" + RIMSKI[datum.getMonthValue() - 1] + "). ";
        tekst += cijena != null
                ? "Cijena AG " + godina.getNaziv() + ": " + UnosFormat.km(cijena) + " mjesečno."
                : "Cijena za AG " + godina.getNaziv() + " još nije unesena.";
        obavezaLabel.setText(tekst);
    }

    private boolean zaduzi() {
        KandidatZaSmjestaj k = studentPolje.getValue();
        if (k == null) {
            prikaziGresku("Izaberite studenta.");
            return false;
        }
        LocalDate datum = UnosFormat.datumIz(datumPolje);
        if (datum == null) {
            prikaziGresku("Upišite ispravan datum zaduženja (npr. 05.10.2026.).");
            return false;
        }
        try {
            smjestajService.zaduzi(k.prijavaId(), soba.getId(), datum, karticaPolje.getText(),
                    napomenaPolje.getText());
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
}
