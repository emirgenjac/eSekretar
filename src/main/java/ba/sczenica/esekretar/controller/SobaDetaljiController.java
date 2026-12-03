package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.StanarSobe;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.service.SobaService;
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

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Ekran "Soba N" (mockup D06-02, FR-08): podaci sobe, trenutni stanari i historija.
 * Zaduži / Premjesti / Razduži su N-03; ovdje su dugmad onemogućena dok SmjestajService ne postoji.
 */
public class SobaDetaljiController {

    static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy.");

    private final SobaService sobaService;
    private Long sobaId;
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
    @FXML private TableColumn<StanarSobe, Void> stanarAkcijeKol;
    @FXML private TableView<StanarSobe> historijaTabela;
    @FXML private TableColumn<StanarSobe, String> histStudentKol;
    @FXML private TableColumn<StanarSobe, LocalDate> histZaduzenKol;
    @FXML private TableColumn<StanarSobe, LocalDate> histRazduzenKol;
    @FXML private TableColumn<StanarSobe, String> histRazlogKol;

    public SobaDetaljiController(AppContext appContext) {
        this(appContext.sobaService());
    }

    public SobaDetaljiController(SobaService sobaService) {
        this.sobaService = sobaService;
    }

    public void setNaNazad(Runnable naNazad) {
        this.naNazad = naNazad;
    }

    @FXML
    private void initialize() {
        stanarStudentKol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPunoIme()));
        stanarZaduzenKol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().datumZaduzenja()));
        stanarZaduzenKol.setCellFactory(k -> datumCelija());
        stanarAkcijeKol.setCellFactory(k -> akcijeCelija());

        histStudentKol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPunoIme()));
        histZaduzenKol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().datumZaduzenja()));
        histZaduzenKol.setCellFactory(k -> datumCelija());
        histRazduzenKol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().datumRazduzenja()));
        histRazduzenKol.setCellFactory(k -> datumCelija());
        histRazlogKol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getRazlogPrikaz()));

        stanariTabela.setPlaceholder(new Label("Soba je prazna."));
        historijaTabela.setPlaceholder(new Label("Nema razduženih."));
        zaduziBtn.setDisable(true); // N-03
        zaduziBtn.setTooltip(new Tooltip("Zaduženje dolazi uz modul Smještaj (N-03)."));
    }

    /** Prikazuje sobu sa datim id-em. */
    public void prikazi(Long sobaId) {
        this.sobaId = sobaId;
        PopunjenostSobe p = sobaService.getPopunjenost(sobaId)
                .orElseThrow(() -> new IllegalArgumentException("Soba ne postoji: " + sobaId));
        Soba s = p.soba();

        naslov.setText("Soba " + s.getBroj());
        spratLabel.setText(Soba.nazivSprata(s.getSprat()));
        tipLabel.setText(s.getTip().getNaziv());
        tipLabel.getStyleClass().setAll("label", "bedz", s.getTip() == TipSobe.MUSKA ? "bedz-m" : "bedz-z");
        kapacitetLabel.setText(String.valueOf(s.getKapacitet()));
        zauzetoLabel.setText(p.zauzeto() + " / " + s.getKapacitet()
                + (p.uUpotrebi() ? " · " + p.slobodno() + " slobodno" : ""));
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

    private static <T> TableCell<T, LocalDate> datumCelija() {
        return new TableCell<>() {
            @Override
            protected void updateItem(LocalDate d, boolean prazno) {
                super.updateItem(d, prazno);
                setText(prazno || d == null ? null : DATUM.format(d));
            }
        };
    }

    private static TableCell<StanarSobe, Void> akcijeCelija() {
        return new TableCell<>() {
            private final Button premjesti = new Button("Premjesti");
            private final Button razduzi = new Button("Razduži");
            private final HBox box = new HBox(6, premjesti, razduzi);

            {
                razduzi.getStyleClass().add("dugme-opasno");
                // N-03: SmjestajService.premjesti / razduzi
                premjesti.setDisable(true);
                razduzi.setDisable(true);
            }

            @Override
            protected void updateItem(Void v, boolean prazno) {
                super.updateItem(v, prazno);
                setGraphic(prazno ? null : box);
            }
        };
    }
}
