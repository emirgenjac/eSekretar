package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.StanarSobe;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.service.AkademskaGodinaService;
import ba.sczenica.esekretar.service.CijenaService;
import ba.sczenica.esekretar.service.SmjestajService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.SobaService;
import ba.sczenica.esekretar.service.UplataService;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Ekran "Soba N" (mockup D06-02, FR-08): podaci sobe, trenutni stanari i historija.
 * Zaduži / Premjesti / Razduži (N-03, FR-09) otvaraju dijaloge smještaja i nakon uspjeha osvježe ekran.
 */
public class SobaDetaljiController {

    static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy.");

    private final SobaService sobaService;
    private final SmjestajService smjestajService;
    private final AkademskaGodinaService godinaService;
    private final CijenaService cijenaService;
    private final UplataService uplataService;
    private Long sobaId;
    private PopunjenostSobe popunjenost;
    private Runnable naNazad = () -> { };

    @FXML private Label naslov;
    @FXML private Button prethodnaBtn;
    @FXML private Button sljedecaBtn;
    @FXML private Button zaduziBtn;
    @FXML private Label spratLabel;
    @FXML private Label tipLabel;
    @FXML private Label kapacitetLabel;
    @FXML private Label zauzetoLabel;
    @FXML private Label statusLabel;
    @FXML private Label napomenaLabel;
    @FXML private Label stanariNaslov;
    @FXML private TableView<StanarSobe> stanariTabela;
    @FXML private TableColumn<StanarSobe, String> stanarStudentKol;
    @FXML private TableColumn<StanarSobe, LocalDate> stanarZaduzenKol;
    @FXML private TableColumn<StanarSobe, StanarSobe> stanarUplateKol;
    @FXML private TableColumn<StanarSobe, Void> stanarAkcijeKol;
    @FXML private TableView<StanarSobe> historijaTabela;
    @FXML private TableColumn<StanarSobe, String> histStudentKol;
    @FXML private TableColumn<StanarSobe, LocalDate> histZaduzenKol;
    @FXML private TableColumn<StanarSobe, LocalDate> histRazduzenKol;
    @FXML private TableColumn<StanarSobe, String> histRazlogKol;

    public SobaDetaljiController(AppContext appContext) {
        this(appContext.sobaService(), appContext.smjestajService(), appContext.akademskaGodinaService(),
                appContext.cijenaService(), appContext.uplataService());
    }

    public SobaDetaljiController(SobaService sobaService, SmjestajService smjestajService,
                                 AkademskaGodinaService godinaService, CijenaService cijenaService,
                                 UplataService uplataService) {
        this.sobaService = sobaService;
        this.smjestajService = smjestajService;
        this.godinaService = godinaService;
        this.cijenaService = cijenaService;
        this.uplataService = uplataService;
    }

    public void setNaNazad(Runnable naNazad) {
        this.naNazad = naNazad;
    }

    @FXML
    private void initialize() {
        stanarStudentKol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPunoIme()));
        stanarZaduzenKol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().datumZaduzenja()));
        stanarZaduzenKol.setCellFactory(k -> datumCelija());
        stanarUplateKol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        stanarUplateKol.setCellFactory(k -> uplateCelija());
        stanarAkcijeKol.setCellFactory(k -> akcijeCelija());

        histStudentKol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPunoIme()));
        histZaduzenKol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().datumZaduzenja()));
        histZaduzenKol.setCellFactory(k -> datumCelija());
        histRazduzenKol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().datumRazduzenja()));
        histRazduzenKol.setCellFactory(k -> datumCelija());
        histRazlogKol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getRazlogPrikaz()));

        stanariTabela.setPlaceholder(new Label("Soba je prazna."));
        historijaTabela.setPlaceholder(new Label("Nema razduženih."));
        zaduziBtn.setOnAction(e -> zaduzi());
    }

    /** Prikazuje sobu sa datim id-em. */
    public void prikazi(Long sobaId) {
        this.sobaId = sobaId;
        PopunjenostSobe p = sobaService.getPopunjenost(sobaId)
                .orElseThrow(() -> new IllegalArgumentException("Soba ne postoji: " + sobaId));
        this.popunjenost = p;
        Soba s = p.soba();

        naslov.setText("Soba " + s.getBroj());
        spratLabel.setText(Soba.nazivSprata(s.getSprat()));
        if (p.spolStanara() == null) {
            tipLabel.setText("nema stanara");
            tipLabel.getStyleClass().setAll("label");
        } else {
            tipLabel.setText("stanari " + p.spolStanara().getOznaka());
            tipLabel.getStyleClass().setAll("label", "bedz", p.spolStanara() == Spol.M ? "bedz-m" : "bedz-z");
        }
        kapacitetLabel.setText(String.valueOf(s.getKapacitet()));
        zauzetoLabel.setText(p.zauzeto() + " / " + s.getKapacitet()
                + (p.uUpotrebi() ? " · " + p.slobodno() + " slobodno" : ""));
        zaduziBtn.setDisable(!p.imaSlobodnih());
        zaduziBtn.setTooltip(p.imaSlobodnih() ? null : new Tooltip(p.uUpotrebi()
                ? "Soba nema slobodnih mjesta." : "Soba nije u upotrebi."));
        statusLabel.setText(s.getStatus().getNaziv());
        statusLabel.getStyleClass().setAll("label", "bedz", p.uUpotrebi() ? "bedz-ok" : "bedz-siva");
        napomenaLabel.setText(s.getNapomena() == null ? "–" : s.getNapomena());

        List<StanarSobe> stanari = sobaService.getStanari(sobaId);
        stanariTabela.getItems().setAll(stanari);
        historijaTabela.getItems().setAll(sobaService.getHistorija(sobaId));

        postaviSusjede();
    }

    private void postaviSusjede() {
        List<PopunjenostSobe> sve = sobaService.getPopunjenost();
        int i = -1;
        for (int j = 0; j < sve.size(); j++) {
            if (sve.get(j).soba().getId().equals(sobaId)) {
                i = j;
                break;
            }
        }
        postaviSusjed(prethodnaBtn, i > 0 ? sve.get(i - 1).soba() : null, "◀ ", "");
        postaviSusjed(sljedecaBtn, i >= 0 && i < sve.size() - 1 ? sve.get(i + 1).soba() : null, "", " ▶");
    }

    private void postaviSusjed(Button b, Soba s, String prije, String poslije) {
        b.setDisable(s == null);
        b.setText(s == null ? prije + poslije : prije + s.getBroj() + poslije);
        b.setOnAction(e -> {
            if (s != null) {
                prikazi(s.getId());
            }
        });
    }

    @FXML
    private void nazad() {
        naNazad.run();
    }

    @FXML
    private void urediSobu() {
        sobaService.getSoba(sobaId).ifPresent(s -> {
            if (SobaDijalogController.prikazi(naslov.getScene().getWindow(), sobaService, s)) {
                prikazi(sobaId);
            }
        });
    }

    private void zaduzi() {
        if (ZaduzenjeDijalogController.prikazi(naslov.getScene().getWindow(), smjestajService, godinaService,
                cijenaService, popunjenost)) {
            prikazi(sobaId);
        }
    }

    private void premjesti(StanarSobe stanar) {
        if (PremjestajDijalogController.prikazi(naslov.getScene().getWindow(), smjestajService, sobaService,
                stanar, popunjenost.soba())) {
            prikazi(sobaId);
        }
    }

    private void razduzi(StanarSobe stanar) {
        if (RazduzenjeDijalogController.prikazi(naslov.getScene().getWindow(), smjestajService, uplataService, stanar,
                popunjenost.soba().getBroj())) {
            prikazi(sobaId);
        }
    }

    private static <T> TableCell<T, LocalDate> datumCelija() {
        return new TableCell<>() {
            @Override
            protected void updateItem(LocalDate d, boolean prazno) {
                super.updateItem(d, prazno);
                setText(prazno || d == null ? null : DATUM.format(d));
            }
        };
    }

    /** Kolona UPLATE iz mockupa D06-02: "uredno" ili "dug 165,00" (N-04). */
    private TableCell<StanarSobe, StanarSobe> uplateCelija() {
        return new TableCell<>() {
            @Override
            protected void updateItem(StanarSobe stanar, boolean prazno) {
                super.updateItem(stanar, prazno);
                setText(null);
                setGraphic(null);
                if (prazno || stanar == null) {
                    return;
                }
                try {
                    uplataService.getKarticaAkoImaSmjestaj(stanar.prijavaId()).ifPresent(k -> {
                        Label bedz = new Label(k.isDuznik() ? "dug " + UnosFormat.iznos(k.dug()) : "uredno");
                        bedz.getStyleClass().addAll("bedz", k.isDuznik() ? "bedz-dug2" : "bedz-ok");
                        setGraphic(bedz);
                    });
                } catch (PoslovnoPraviloException e) {
                    setText("—");
                }
            }
        };
    }

    private TableCell<StanarSobe, Void> akcijeCelija() {
        return new TableCell<>() {
            private final Button premjesti = new Button("Premjesti");
            private final Button razduzi = new Button("Razduži");
            private final HBox box = new HBox(6, premjesti, razduzi);

            {
                razduzi.getStyleClass().add("dugme-opasno");
                premjesti.setOnAction(e -> premjesti(getTableView().getItems().get(getIndex())));
                razduzi.setOnAction(e -> razduzi(getTableView().getItems().get(getIndex())));
                // dugmad se ne skupljaju u "Premj…" / "Razd…"
                premjesti.setMinWidth(Region.USE_PREF_SIZE);
                razduzi.setMinWidth(Region.USE_PREF_SIZE);
                box.setMinWidth(Region.USE_PREF_SIZE);
            }

            @Override
            protected void updateItem(Void v, boolean prazno) {
                super.updateItem(v, prazno);
                setGraphic(prazno ? null : box);
            }

            @Override
            protected void layoutChildren() {
                super.layoutChildren();
                // kolona je uvijek dovoljno široka za oba dugmeta (font i skaliranje ekrana)
                double potrebno = Math.ceil(box.prefWidth(-1) + snappedLeftInset() + snappedRightInset());
                if (getTableColumn() != null && potrebno > getTableColumn().getMinWidth()) {
                    getTableColumn().setMinWidth(potrebno);
                }
            }
        };
    }
}
