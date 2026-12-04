package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.SobaFilter;
import ba.sczenica.esekretar.model.SobeSazetak;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.service.AkademskaGodinaService;
import ba.sczenica.esekretar.report.FormatIzvoza;
import ba.sczenica.esekretar.service.CijenaService;
import ba.sczenica.esekretar.service.IzvjestajService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.SmjestajService;
import ba.sczenica.esekretar.service.SobaService;
import ba.sczenica.esekretar.ui.AlertUtil;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Ekran "Sobe — pregled po spratovima" (mockup D06-01, FR-07, FR-08).
 * Klik na sobu otvara detalje; desni klik nudi Zaduži / Uredi / Obriši.
 */
public class SobeController {

    private static final Integer SVI_SPRATOVI = Integer.MIN_VALUE;
    private static final String TIP_SVI = "Tip: svi";
    private static final String TIP_MUSKA = "Tip: muške";
    private static final String TIP_ZENSKA = "Tip: ženske";

    private final SobaService sobaService;
    private final SmjestajService smjestajService;
    private final AkademskaGodinaService godinaService;
    private final CijenaService cijenaService;
    private final IzvjestajService izvjestajService;
    private Consumer<Long> naOtvoriSobu = id -> { };
    private List<PopunjenostSobe> prikazane = List.of();

    @FXML private ComboBox<Integer> spratFilter;
    @FXML private ComboBox<String> tipFilter;
    @FXML private CheckBox samoSlobodne;
    @FXML private Button izveziPdf;
    @FXML private Button izveziExcel;
    @FXML private Label mjestaLabel;
    @FXML private Label zauzetoLabel;
    @FXML private Label slobodnoLabel;
    @FXML private Label slobodnoPoTipuLabel;
    @FXML private Label popunjenostLabel;
    @FXML private VBox spratoviBox;

    private static final String NASLOV = "Sobe";

    public SobeController(AppContext appContext) {
        this(appContext.sobaService(), appContext.smjestajService(), appContext.akademskaGodinaService(),
                appContext.cijenaService(), appContext.izvjestajService());
    }

    public SobeController(SobaService sobaService, SmjestajService smjestajService,
                          AkademskaGodinaService godinaService, CijenaService cijenaService,
                          IzvjestajService izvjestajService) {
        this.sobaService = sobaService;
        this.smjestajService = smjestajService;
        this.godinaService = godinaService;
        this.cijenaService = cijenaService;
        this.izvjestajService = izvjestajService;
    }

    /** Šta se dešava na klik sobe (glavni prozor otvara detalje). */
    public void setNaOtvoriSobu(Consumer<Long> naOtvoriSobu) {
        this.naOtvoriSobu = naOtvoriSobu;
    }

    @FXML
    private void initialize() {
        spratFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer s) {
                if (s == null || SVI_SPRATOVI.equals(s)) {
                    return "Sprat: svi";
                }
                return "Sprat: " + Soba.nazivSprata(s);
            }

            @Override
            public Integer fromString(String s) {
                return null;
            }
        });
        tipFilter.getItems().setAll(TIP_SVI, TIP_MUSKA, TIP_ZENSKA);
        tipFilter.setValue(TIP_SVI);
        spratFilter.valueProperty().addListener((o, a, b) -> osvjezi());
        tipFilter.valueProperty().addListener((o, a, b) -> osvjezi());
        samoSlobodne.selectedProperty().addListener((o, a, b) -> osvjezi());

        osvjeziSpratove();
        osvjezi();
    }

    /** Ponovo učitava sobe (npr. kad se ekran ponovo prikaže). */
    public void osvjezi() {
        List<PopunjenostSobe> sve = sobaService.getPopunjenost();
        prikaziSazetak(sobaService.getSazetak(sve));

        Integer sprat = spratFilter.getValue();
        SobaFilter filter = new SobaFilter(
                sprat == null || SVI_SPRATOVI.equals(sprat) ? null : sprat,
                odabraniTip(),
                samoSlobodne.isSelected());

        Map<Integer, List<PopunjenostSobe>> poSpratu = new TreeMap<>();
        for (PopunjenostSobe p : sve) {
            if (filter.odgovara(p)) {
                poSpratu.computeIfAbsent(p.soba().getSprat(), k -> new ArrayList<>()).add(p);
            }
        }
        prikazane = poSpratu.values().stream().flatMap(List::stream).toList();

        spratoviBox.getChildren().clear();
        if (poSpratu.isEmpty()) {
            Label prazno = new Label("Nema soba za odabrane filtere.");
            prazno.getStyleClass().add("prazno");
            spratoviBox.getChildren().add(prazno);
            return;
        }
        poSpratu.forEach((s, sobe) -> {
            Label naslov = new Label(naslovSprata(s, sobe));
            naslov.getStyleClass().add("sprat-naslov");
            FlowPane kartice = new FlowPane(8, 8);
            sobe.forEach(p -> kartice.getChildren().add(kartica(p)));
            spratoviBox.getChildren().addAll(naslov, kartice);
        });
    }

    @FXML
    private void izveziPdf() {
        izvezi(FormatIzvoza.PDF);
    }

    @FXML
    private void izveziExcel() {
        izvezi(FormatIzvoza.XLSX);
    }

    /** Izvoz soba koje su sada na ekranu (N-05), s opisom filtera u podnaslovu. */
    private void izvezi(FormatIzvoza format) {
        IzvozFajla.izvezi(spratoviBox.getScene().getWindow(), izvjestajService, format,
                () -> izvjestajService.sobe(prikazane, opisFiltera()), List.of(izveziPdf, izveziExcel));
    }

    private String opisFiltera() {
        List<String> dijelovi = new ArrayList<>();
        Integer sprat = spratFilter.getValue();
        if (sprat != null && !SVI_SPRATOVI.equals(sprat)) {
            dijelovi.add(Soba.nazivSprata(sprat));
        }
        TipSobe tip = odabraniTip();
        if (tip != null) {
            dijelovi.add(tip == TipSobe.MUSKA ? "muške sobe" : "ženske sobe");
        }
        if (samoSlobodne.isSelected()) {
            dijelovi.add("samo sa slobodnim mjestima");
        }
        return String.join(", ", dijelovi);
    }

    private TipSobe odabraniTip() {
        String t = tipFilter.getValue();
        if (t == null) {
            return null;
        }
        return switch (t) {
            case TIP_MUSKA -> TipSobe.MUSKA;
            case TIP_ZENSKA -> TipSobe.ZENSKA;
            default -> null;
        };
    }

    private void osvjeziSpratove() {
        Integer odabran = spratFilter.getValue();
        List<Integer> stavke = new ArrayList<>();
        stavke.add(SVI_SPRATOVI);
        stavke.addAll(sobaService.getSpratovi());
        spratFilter.getItems().setAll(stavke);
        spratFilter.setValue(odabran != null && stavke.contains(odabran) ? odabran : SVI_SPRATOVI);
    }

    private void prikaziSazetak(SobeSazetak s) {
        mjestaLabel.setText(String.valueOf(s.mjesta()));
        zauzetoLabel.setText(String.valueOf(s.zauzeto()));
        slobodnoLabel.setText(String.valueOf(s.slobodno()));
        slobodnoPoTipuLabel.setText("(M " + s.slobodnoMuska() + " · Ž " + s.slobodnoZenska() + ")");
        popunjenostLabel.setText(s.popunjenostProcenat() + " %");
    }

    private static String naslovSprata(int sprat, List<PopunjenostSobe> sobe) {
        String naziv = Soba.nazivSprata(sprat).toUpperCase();
        String prva = sobe.get(0).soba().getBroj();
        String zadnja = sobe.get(sobe.size() - 1).soba().getBroj();
        return naziv + " · " + (prva.equals(zadnja) ? "SOBA " + prva : "SOBE " + prva + "–" + zadnja);
    }

    private VBox kartica(PopunjenostSobe p) {
        Soba s = p.soba();

        Label broj = new Label(s.getBroj());
        broj.getStyleClass().add("soba-broj");
        Label tip = new Label(s.getTip().getOznaka());
        tip.getStyleClass().addAll("bedz", s.getTip() == TipSobe.MUSKA ? "bedz-m" : "bedz-z");
        broj.setMinWidth(Region.USE_PREF_SIZE);
        tip.setMinWidth(Region.USE_PREF_SIZE);
        Region razmak = new Region();
        HBox.setHgrow(razmak, javafx.scene.layout.Priority.ALWAYS);
        HBox gore = new HBox(6, broj, razmak, tip);

        HBox tacke = new HBox(3);
        for (int i = 0; i < s.getKapacitet(); i++) {
            Circle c = new Circle(4.5);
            c.getStyleClass().add(i < p.zauzeto() ? "mjesto-zauzeto" : "mjesto-slobodno");
            c.getStyleClass().add(s.getTip() == TipSobe.MUSKA ? "mjesto-m" : "mjesto-z");
            tacke.getChildren().add(c);
        }

        Label stanje = new Label(p.uUpotrebi()
                ? p.zauzeto() + "/" + s.getKapacitet()
                : s.getStatus().getNaziv());
        stanje.getStyleClass().add("soba-stanje");
        stanje.setMinWidth(Region.USE_PREF_SIZE);

        VBox k = new VBox(4, gore, tacke, stanje);
        k.getStyleClass().add("soba-kartica");
        if (!p.uUpotrebi()) {
            k.getStyleClass().add("van-upotrebe");
        } else if (p.imaSlobodnih()) {
            k.getStyleClass().add("slobodna");
        }
        Tooltip.install(k, new Tooltip("Soba " + s.getBroj() + " · " + Soba.nazivSprata(s.getSprat())
                + " · " + s.getTip().getNaziv() + " · " + s.getStatus().getNaziv()
                + (s.getNapomena() != null ? "\n" + s.getNapomena() : "")));

        k.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                naOtvoriSobu.accept(s.getId());
            }
        });
        k.setOnContextMenuRequested(e -> {
            meni(p).show(k, e.getScreenX(), e.getScreenY());
            e.consume();
        });
        return k;
    }

    private ContextMenu meni(PopunjenostSobe p) {
        Soba s = p.soba();
        MenuItem detalji = new MenuItem("Detalji");
        detalji.setOnAction(e -> naOtvoriSobu.accept(s.getId()));
        MenuItem zaduzi = new MenuItem("Zaduži studenta…");
        zaduzi.setDisable(!p.imaSlobodnih());
        zaduzi.setOnAction(e -> {
            if (ZaduzenjeDijalogController.prikazi(spratoviBox.getScene().getWindow(), smjestajService,
                    godinaService, cijenaService, p)) {
                osvjezi();
            }
        });
        MenuItem uredi = new MenuItem("Uredi sobu…");
        uredi.setOnAction(e -> urediSobu(s.getId()));
        MenuItem obrisi = new MenuItem("Obriši sobu");
        obrisi.setOnAction(e -> obrisiSobu(s));
        return new ContextMenu(detalji, zaduzi, uredi, new SeparatorMenuItem(), obrisi);
    }

    @FXML
    private void novaSoba() {
        Soba nova = new Soba();
        Integer sprat = spratFilter.getValue();
        if (sprat != null && !SVI_SPRATOVI.equals(sprat)) {
            nova.setSprat(sprat);
        }
        nova.setKapacitet(2);
        if (SobaDijalogController.prikazi(spratoviBox.getScene().getWindow(), sobaService, nova)) {
            osvjeziSpratove();
            osvjezi();
        }
    }

    private void urediSobu(Long id) {
        sobaService.getSoba(id).ifPresent(s -> {
            if (SobaDijalogController.prikazi(spratoviBox.getScene().getWindow(), sobaService, s)) {
                osvjeziSpratove();
                osvjezi();
            }
        });
    }

    private void obrisiSobu(Soba s) {
        if (!sobaService.mozeSeObrisati(s.getId())) {
            AlertUtil.error(NASLOV, "Soba " + s.getBroj() + " ima historiju smještaja i ne može se obrisati.\n"
                    + "Umjesto toga u \"Uredi sobu\" postavite status \"van upotrebe\".");
            return;
        }
        if (!AlertUtil.confirm(NASLOV, "Obrisati sobu " + s.getBroj() + "?")) {
            return;
        }
        try {
            sobaService.obrisi(s.getId());
        } catch (PoslovnoPraviloException e) {
            AlertUtil.error(NASLOV, e.getMessage());
        }
        osvjeziSpratove();
        osvjezi();
    }
}
