package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.MjesecUplate;
import ba.sczenica.esekretar.model.Mjeseci;
import ba.sczenica.esekretar.model.StanjeMjeseca;
import ba.sczenica.esekretar.model.Uplata;
import ba.sczenica.esekretar.service.ObracunUplata;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.UplataService;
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
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Dijalog "Unos uplate" (mockup D06-06, FR-12). Ako za izabrani mjesec uplata već postoji, nudi izmjenu
 * i brisanje (nema rata). Desno je kartica dugovanja izabranog studenta.
 */
public class UnosUplateDijalogController {

    static final String NASLOV = "Unos uplate";

    private final UplataService uplataService;
    private List<KarticaUplata> svi = List.of();
    private Uplata postojeca;
    private boolean snimljeno;

    @FXML private DialogPane dialogPane;
    @FXML private TextField pretragaPolje;
    @FXML private ComboBox<KarticaUplata> studentPolje;
    @FXML private ComboBox<YearMonth> mjesecPolje;
    @FXML private TextField iznosPolje;
    @FXML private DatePicker datumPolje;
    @FXML private TextField priznanicaPolje;
    @FXML private Label infoLabel;
    @FXML private GridPane karticaGrid;
    @FXML private Label greskaLabel;
    @FXML private ButtonType snimiTip;
    @FXML private ButtonType snimiNoviTip;
    @FXML private ButtonType obrisiTip;

    public UnosUplateDijalogController(UplataService uplataService) {
        this.uplataService = uplataService;
    }

    /**
     * @param studenti  prijave AG sa smještajem (redovi matrice)
     * @param prijavaId unaprijed izabran student ili {@code null}
     * @param mjesec    unaprijed izabran mjesec (npr. 11) ili {@code null}
     * @return true ako je nešto snimljeno ili obrisano
     */
    public static boolean prikazi(Window vlasnik, UplataService uplataService, AkademskaGodina godina,
                                  List<KarticaUplata> studenti, Long prijavaId, Integer mjesec) {
        if (studenti.isEmpty()) {
            AlertUtil.info(NASLOV, "U akademskoj godini " + godina.getNaziv()
                    + " još niko nije zadužen u sobu, pa nema kome unijeti uplatu.");
            return false;
        }
        FXMLLoader loader = new FXMLLoader(UnosUplateDijalogController.class
                .getResource("/view/unos-uplate-dijalog.fxml"));
        loader.setControllerFactory(k -> new UnosUplateDijalogController(uplataService));
        DialogPane pane;
        try {
            pane = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        UnosUplateDijalogController c = loader.getController();
        c.postavi(godina, studenti, prijavaId, mjesec);

        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(vlasnik);
        d.setTitle(NASLOV);
        d.setDialogPane(pane);
        d.showAndWait();
        return c.snimljeno;
    }

    @FXML
    private void initialize() {
        UnosFormat.postaviDatum(datumPolje);
        datumPolje.setPromptText("dd.mm.gggg.");
        greskaLabel.setManaged(false);
        greskaLabel.setVisible(false);
        studentPolje.setConverter(new StringConverter<>() {
            @Override
            public String toString(KarticaUplata k) {
                return k == null ? "" : opisStudenta(k);
            }

            @Override
            public KarticaUplata fromString(String s) {
                return null;
            }
        });
        mjesecPolje.setConverter(new StringConverter<>() {
            @Override
            public String toString(YearMonth m) {
                return m == null ? "" : Mjeseci.rimski(m);
            }

            @Override
            public YearMonth fromString(String s) {
                return null;
            }
        });
        pretragaPolje.textProperty().addListener((o, a, b) -> filtriraj(b));
        studentPolje.valueProperty().addListener((o, a, b) -> {
            if (b != null) {
                mjesecPolje.setValue(predlozeniMjesec(b));
            }
            osvjeziMjesec();
        });
        mjesecPolje.valueProperty().addListener((o, a, b) -> osvjeziMjesec());

        Button snimi = (Button) dialogPane.lookupButton(snimiTip);
        snimi.getStyleClass().add("dugme-glavno");
        snimi.addEventFilter(ActionEvent.ACTION, e -> {
            if (!snimi()) {
                e.consume();
            }
        });
        Button snimiNovi = (Button) dialogPane.lookupButton(snimiNoviTip);
        snimiNovi.addEventFilter(ActionEvent.ACTION, e -> {
            e.consume();
            if (snimi()) {
                YearMonth mjesec = mjesecPolje.getValue();
                pretragaPolje.clear();
                studentPolje.setValue(null);
                mjesecPolje.setValue(mjesec);
                infoLabel.setText("Uplata snimljena. Izaberite sljedećeg studenta.");
                studentPolje.requestFocus();
            }
        });
        Button obrisi = (Button) dialogPane.lookupButton(obrisiTip);
        obrisi.getStyleClass().add("dugme-opasno");
        obrisi.addEventFilter(ActionEvent.ACTION, e -> {
            if (!obrisi()) {
                e.consume();
            }
        });
    }

    private void postavi(AkademskaGodina godina, List<KarticaUplata> studenti, Long prijavaId, Integer mjesec) {
        dialogPane.setHeaderText("Unos uplate — AG " + godina.getNaziv());
        svi = List.copyOf(studenti);
        studentPolje.getItems().setAll(svi);
        mjesecPolje.getItems().setAll(ObracunUplata.mjeseci(godina));
        if (prijavaId != null) {
            svi.stream().filter(k -> k.prijavaId().equals(prijavaId)).findFirst().ifPresent(studentPolje::setValue);
        }
        if (mjesec != null) {
            mjesecPolje.getItems().stream().filter(m -> m.getMonthValue() == mjesec).findFirst()
                    .ifPresent(mjesecPolje::setValue);
        }
        if (mjesecPolje.getValue() == null) {
            YearMonth sad = YearMonth.from(uplataService.danas());
            mjesecPolje.setValue(mjesecPolje.getItems().contains(sad) ? sad : mjesecPolje.getItems().getFirst());
        }
        osvjeziMjesec();
    }

    private void filtriraj(String tekst) {
        String t = tekst == null ? "" : tekst.strip().toLowerCase(Locale.ROOT);
        KarticaUplata izabran = studentPolje.getValue();
        List<KarticaUplata> nadjeni = svi.stream()
                .filter(k -> t.isEmpty() || opisStudenta(k).toLowerCase(Locale.ROOT).contains(t))
                .toList();
        studentPolje.getItems().setAll(nadjeni);
        if (izabran != null && nadjeni.contains(izabran)) {
            studentPolje.setValue(izabran);
        } else if (nadjeni.size() == 1) {
            studentPolje.setValue(nadjeni.getFirst());
        }
        if (!t.isEmpty() && !nadjeni.isEmpty()) {
            studentPolje.show();
        }
    }

    /** Prvi neplaćeni mjesec, inače tekući/sljedeći mjesec u kojem student plaća. */
    private YearMonth predlozeniMjesec(KarticaUplata k) {
        Optional<MjesecUplate> neplacen = k.mjeseci().stream()
                .filter(m -> m.stanje() == StanjeMjeseca.NEPLACENO).findFirst();
        if (neplacen.isPresent()) {
            return neplacen.get().mjesec();
        }
        return k.mjeseci().stream().filter(m -> m.stanje() == StanjeMjeseca.NIJE_DOSPJELO).findFirst()
                .map(MjesecUplate::mjesec).orElse(mjesecPolje.getValue());
    }

    /** Puni polja prema izabranom studentu i mjesecu: postojeća uplata (izmjena) ili prijedlog. */
    private void osvjeziMjesec() {
        sakrijGresku();
        KarticaUplata k = studentPolje.getValue();
        YearMonth m = mjesecPolje.getValue();
        postojeca = null;
        if (k == null || m == null) {
            iznosPolje.clear();
            priznanicaPolje.clear();
            datumPolje.setValue(uplataService.danas());
            infoLabel.setText("Iznos se predlaže iz cijene AG. Jedna uplata po mjesecu (bez rata).");
            prikaziKarticu(null);
            postaviDugmad();
            return;
        }
        postojeca = uplataService.getUplata(k.prijavaId(), m.getMonthValue()).orElse(null);
        if (postojeca != null) {
            iznosPolje.setText(UnosFormat.iznos(postojeca.getIznos()));
            datumPolje.setValue(postojeca.getDatumUplate());
            priznanicaPolje.setText(postojeca.getBrojPriznanice() == null ? "" : postojeca.getBrojPriznanice());
            infoLabel.setText("Za " + Mjeseci.rimski(m) + " uplata već postoji (bez rata), pa se nudi izmjena.");
        } else {
            iznosPolje.setText(UnosFormat.iznos(k.cijena()));
            datumPolje.setValue(uplataService.danas());
            priznanicaPolje.clear();
            MjesecUplate mu = k.mjesec(m.getMonthValue());
            infoLabel.setText(mu != null && !mu.imaObavezu()
                    ? "Student nije bio u domu u mjesecu " + Mjeseci.rimski(m) + "; uplata se ne može unijeti."
                    : "Iznos predložen iz cijene AG. Jedna uplata po mjesecu (bez rata).");
        }
        prikaziKarticu(k);
        postaviDugmad();
    }

    private void postaviDugmad() {
        Button obrisi = (Button) dialogPane.lookupButton(obrisiTip);
        obrisi.setVisible(postojeca != null);
        obrisi.setManaged(postojeca != null);
        ((Button) dialogPane.lookupButton(snimiTip)).setText(postojeca != null ? "Snimi izmjenu" : "Snimi uplatu");
    }

    private void prikaziKarticu(KarticaUplata k) {
        karticaGrid.getChildren().clear();
        if (k == null) {
            karticaGrid.add(sitno("Izaberite studenta."), 0, 0, 3, 1);
            return;
        }
        karticaGrid.add(naslov("MJ."), 0, 0);
        karticaGrid.add(naslov("OBAVEZA"), 1, 0);
        karticaGrid.add(naslov("UPLAĆENO"), 2, 0);
        int red = 1;
        for (MjesecUplate mu : k.mjeseci()) {
            if (!mu.imaObavezu() && mu.uplata() == null) {
                continue;
            }
            boolean dospjelo = mu.stanje() != StanjeMjeseca.NIJE_DOSPJELO;
            Label mj = new Label(Mjeseci.rimski(mu.broj()));
            Label obaveza = desno(UnosFormat.iznos(mu.obaveza()));
            Label uplaceno = desno(mu.uplata() != null ? UnosFormat.iznos(mu.uplaceno())
                    : dospjelo ? "0,00" : "nije dospjelo");
            if (!dospjelo) {
                obaveza.getStyleClass().add("sazetak-sitno");
                uplaceno.getStyleClass().add("sazetak-sitno");
            } else if (mu.stanje() == StanjeMjeseca.NEPLACENO) {
                uplaceno.getStyleClass().add("celija-dug");
            } else if (mu.stanje() == StanjeMjeseca.ZA_POVRAT) {
                uplaceno.getStyleClass().add("celija-povrat");
            }
            if (mu.mjesec().equals(mjesecPolje.getValue())) {
                for (Label l : List.of(mj, obaveza, uplaceno)) {
                    l.getStyleClass().add("kartica-red-izabran");
                    l.setMaxWidth(Double.MAX_VALUE);
                }
            }
            karticaGrid.addRow(red++, mj, obaveza, uplaceno);
        }
        Label dug = desno(UnosFormat.iznos(k.dug()));
        dug.getStyleClass().add(k.isDuznik() ? "celija-dug" : "celija-ok");
        Label dugNaslov = new Label("Dug");
        dugNaslov.getStyleClass().add("kartica-naslov");
        karticaGrid.add(dugNaslov, 0, red);
        karticaGrid.add(dug, 2, red);
    }

    private boolean snimi() {
        sakrijGresku();
        KarticaUplata k = studentPolje.getValue();
        YearMonth m = mjesecPolje.getValue();
        if (k == null) {
            prikaziGresku("Izaberite studenta.");
            return false;
        }
        if (m == null) {
            prikaziGresku("Izaberite mjesec.");
            return false;
        }
        LocalDate datum = UnosFormat.datumIz(datumPolje);
        if (datum == null && !datumPolje.getEditor().getText().isBlank()) {
            prikaziGresku("Upišite ispravan datum uplate (npr. 18.11.2026.).");
            return false;
        }
        try {
            BigDecimal iznos = parseIznos(iznosPolje.getText());
            if (postojeca != null) {
                postojeca.setIznos(iznos);
                postojeca.setDatumUplate(datum);
                postojeca.setBrojPriznanice(priznanicaPolje.getText());
                uplataService.izmijeni(postojeca);
            } else {
                uplataService.evidentiraj(k.prijavaId(), m.getMonthValue(), iznos, datum,
                        priznanicaPolje.getText(), null);
            }
            snimljeno = true;
            osvjeziStudenta(k.prijavaId());
            return true;
        } catch (ValidacijaException | PoslovnoPraviloException e) {
            prikaziGresku(e.getMessage());
            return false;
        }
    }

    private boolean obrisi() {
        if (postojeca == null) {
            return false;
        }
        KarticaUplata k = studentPolje.getValue();
        if (!AlertUtil.confirm(NASLOV, "Obrisati uplatu za " + Mjeseci.rimski(postojeca.getMjesec()) + " ("
                + UnosFormat.km(postojeca.getIznos()) + ") za " + k.punoIme() + "?")) {
            return false;
        }
        try {
            uplataService.obrisi(postojeca.getId());
            snimljeno = true;
            return true;
        } catch (PoslovnoPraviloException e) {
            prikaziGresku(e.getMessage());
            return false;
        }
    }

    /** Poslije snimanja: nova kartica studenta (dug, boje) u listi i desno. */
    private void osvjeziStudenta(Long prijavaId) {
        KarticaUplata nova = uplataService.getKartica(prijavaId, uplataService.danas());
        svi = svi.stream().map(s -> s.prijavaId().equals(prijavaId) ? nova : s).toList();
        YearMonth m = mjesecPolje.getValue();
        filtriraj(pretragaPolje.getText());
        studentPolje.setValue(nova);
        mjesecPolje.setValue(m);
        osvjeziMjesec();
    }

    private static BigDecimal parseIznos(String tekst) {
        try {
            return UnosFormat.parseIznos(tekst);
        } catch (ValidacijaException e) {
            throw new ValidacijaException("Iznos nije ispravan broj (npr. 165,00).");
        }
    }

    static String opisStudenta(KarticaUplata k) {
        return k.punoIme() + " — soba " + k.soba() + (k.aktivan() ? "" : " (razdužen)");
    }

    private static Label naslov(String tekst) {
        Label l = new Label(tekst);
        l.getStyleClass().add("kartica-naslov");
        return l;
    }

    private static Label sitno(String tekst) {
        Label l = new Label(tekst);
        l.getStyleClass().add("sazetak-sitno");
        return l;
    }

    private static Label desno(String tekst) {
        Label l = new Label(tekst);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setStyle("-fx-alignment: center-right;");
        return l;
    }

    private void prikaziGresku(String poruka) {
        greskaLabel.setText(poruka);
        greskaLabel.setManaged(true);
        greskaLabel.setVisible(true);
        prilagodiProzor();
    }

    private void sakrijGresku() {
        greskaLabel.setManaged(false);
        greskaLabel.setVisible(false);
        prilagodiProzor();
    }

    /** Prozor dijaloga se sam ne poveća kad se pokaže poruka, pa bi dugmad ostala odsječena. */
    private void prilagodiProzor() {
        if (dialogPane.getScene() != null && dialogPane.getScene().getWindow() != null) {
            dialogPane.getScene().getWindow().sizeToScene();
        }
    }
}
