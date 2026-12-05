package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.RedListeCekanja;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.service.ListaCekanjaService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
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
 * Dijalog "Primi sa liste čekanja" (D05-05). Nudi samo aktivne sobe sa slobodnim mjestom za spol
 * studenta; prijem i zaduženje snima {@link ListaCekanjaService#primi} u jednoj transakciji.
 */
public class PrimiDijalogController {

    static final String NASLOV = "Primi sa liste čekanja";
    private static final String[] RIMSKI = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"};

    private final ListaCekanjaService listaService;
    private RedListeCekanja red;
    private AkademskaGodina godina;
    private BigDecimal cijena;

    @FXML private DialogPane dialogPane;
    @FXML private ComboBox<PopunjenostSobe> sobaPolje;
    @FXML private Label sobeNapomena;
    @FXML private DatePicker datumPolje;
    @FXML private Label periodLabel;
    @FXML private TextField karticaPolje;
    @FXML private TextField napomenaPolje;
    @FXML private Label infoLabel;
    @FXML private Label greskaLabel;
    @FXML private ButtonType primiTip;

    public PrimiDijalogController(ListaCekanjaService listaService) {
        this.listaService = listaService;
    }

    /**
     * @param cijena mjesečna cijena AG ili null ako još nije unesena
     * @return true ako je student primljen i zadužen
     */
    public static boolean prikazi(Window vlasnik, ListaCekanjaService listaService, RedListeCekanja red,
                                  AkademskaGodina godina, BigDecimal cijena) {
        FXMLLoader loader = new FXMLLoader(PrimiDijalogController.class.getResource("/view/primi-dijalog.fxml"));
        loader.setControllerFactory(k -> new PrimiDijalogController(listaService));
        DialogPane pane;
        try {
            pane = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        PrimiDijalogController c = loader.getController();
        c.postavi(red, godina, cijena);

        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(vlasnik);
        d.setTitle(NASLOV);
        d.setDialogPane(pane);
        return d.showAndWait().filter(b -> b == c.primiTip).isPresent();
    }

    @FXML
    private void initialize() {
        datumPolje.setConverter(UnosFormat.datumConverter());
        datumPolje.setPromptText("dd.mm.gggg.");
        datumPolje.valueProperty().addListener((o, s, n) -> osvjeziInfo(n));
        sobaPolje.setCellFactory(l -> new SobaCell(null));
        // Vlastita button cell ne prikazuje promptText ComboBox-a, pa ga prikazuje sama.
        sobaPolje.setButtonCell(new SobaCell(sobaPolje.getPromptText()));
        sakrijGresku();

        Button primi = (Button) dialogPane.lookupButton(primiTip);
        primi.setDefaultButton(true);
        primi.addEventFilter(ActionEvent.ACTION, e -> {
            if (!primi()) {
                e.consume();
            }
        });
    }

    private void postavi(RedListeCekanja r, AkademskaGodina g, BigDecimal c) {
        this.red = r;
        this.godina = g;
        this.cijena = c;
        dialogPane.setHeaderText(NASLOV + " · " + r.getPunoIme() + " (" + r.spol().getOznaka() + ", rang "
                + r.rang() + ")");

        List<PopunjenostSobe> sobe = listaService.getSlobodneSobe(r.spol());
        sobaPolje.getItems().setAll(sobe);
        String vrsta = r.spol() == Spol.M ? "muške" : "ženske";
        sobeNapomena.setText(sobe.isEmpty()
                ? "Nema " + vrsta + " sobe sa slobodnim mjestom. Student ostaje na listi dok se mjesto ne oslobodi."
                : "Samo " + vrsta + " sobe sa slobodnim mjestom (spol = tip sobe).");
        if (sobe.size() == 1) {
            sobaPolje.setValue(sobe.getFirst());
        }

        periodLabel.setText("U periodu AG: " + UnosFormat.datum(g.getDatumOd()) + " – "
                + UnosFormat.datum(g.getDatumDo()));
        LocalDate danas = LocalDate.now();
        boolean vanAg = danas.isBefore(g.getDatumOd()) || danas.isAfter(g.getDatumDo());
        datumPolje.setValue(vanAg ? g.getDatumOd() : danas);
        karticaPolje.setText(r.brojKartice() == null ? "" : r.brojKartice());
        osvjeziInfo(datumPolje.getValue());
    }

    private void osvjeziInfo(LocalDate datum) {
        if (red == null) {
            return;
        }
        String student = red.spol() == Spol.M ? "student ostaje" : "studentica ostaje";
        String tekst = "Status: lista čekanja → primljen (primljen naknadno). Prijem i zaduženje sobe se snimaju "
                + "zajedno: ako zaduženje ne uspije, " + student + " na listi.";
        if (datum != null) {
            String mjesec = RIMSKI[datum.getMonthValue() - 1];
            tekst += cijena != null
                    ? " Plaćanje kreće od " + mjesec + ", " + UnosFormat.km(cijena) + " mjesečno."
                    : " Plaćanje kreće od " + mjesec + "; cijena AG još nije unesena.";
        }
        infoLabel.setText(tekst);
    }

    private boolean primi() {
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
            listaService.primi(red.prijavaId(), soba.soba().getId(), datum, karticaPolje.getText(),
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

    /** "20 · 2. sprat, ženska · 2/3, slobodno 1" kao u mockupu. */
    static String opisSobe(PopunjenostSobe p) {
        Soba s = p.soba();
        return s.getBroj() + " · " + Soba.nazivSprata(s.getSprat()) + ", " + s.getTip().getNaziv() + " · "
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
