package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.model.AuditFilter;
import ba.sczenica.esekretar.model.AuditZapis;
import ba.sczenica.esekretar.model.Korisnik;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import ba.sczenica.esekretar.service.AuditService;
import ba.sczenica.esekretar.service.KorisnikService;
import ba.sczenica.esekretar.service.ValidacijaException;
import ba.sczenica.esekretar.ui.AlertUtil;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;

/** Ekran "Historija promjena" (Z-03, FR-22, UC-23). Zove samo AuditService i KorisnikService. */
public class HistorijaPromjenaController {

    private static final String NASLOV = "Historija promjena";
    private static final DateTimeFormatter VRIJEME = DateTimeFormatter.ofPattern("dd.MM.yyyy. HH:mm:ss");

    private final AuditService auditService;
    private final KorisnikService korisnikService;

    @FXML private DatePicker dpOd;
    @FXML private DatePicker dpDo;
    @FXML private ComboBox<Opcija<PodrucjeAudita>> cbPodrucje;
    @FXML private ComboBox<Opcija<Long>> cbKorisnik;
    @FXML private TextField txtTrazi;
    @FXML private TableView<AuditZapis> tabela;
    @FXML private TableColumn<AuditZapis, String> colVrijeme;
    @FXML private TableColumn<AuditZapis, String> colKorisnik;
    @FXML private TableColumn<AuditZapis, String> colAkcija;
    @FXML private TableColumn<AuditZapis, String> colPodrucje;
    @FXML private TableColumn<AuditZapis, String> colOpis;
    @FXML private Label lblBroj;

    public HistorijaPromjenaController(AppContext appContext) {
        this.auditService = appContext.auditService();
        this.korisnikService = appContext.korisnikService();
    }

    @FXML
    private void initialize() {
        dpOd.setConverter(UnosFormat.datumConverter());
        dpDo.setConverter(UnosFormat.datumConverter());

        List<Opcija<PodrucjeAudita>> podrucja = new ArrayList<>();
        podrucja.add(new Opcija<>("Sva područja", null));
        for (PodrucjeAudita p : PodrucjeAudita.values()) {
            podrucja.add(new Opcija<>(p.getNaziv(), p));
        }
        cbPodrucje.setItems(FXCollections.observableArrayList(podrucja));
        cbPodrucje.getSelectionModel().selectFirst();

        List<Opcija<Long>> korisnici = new ArrayList<>();
        korisnici.add(new Opcija<>("Svi korisnici", null));
        for (Korisnik k : korisnikService.lista()) {
            korisnici.add(new Opcija<>(k.getPrikaznoIme(), k.getId()));
        }
        cbKorisnik.setItems(FXCollections.observableArrayList(korisnici));
        cbKorisnik.getSelectionModel().selectFirst();

        colVrijeme.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().vrijeme() == null ? "" : VRIJEME.format(c.getValue().vrijeme())));
        colKorisnik.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().korisnik() == null ? "—" : c.getValue().korisnik()));
        colAkcija.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().akcija() == null ? "" : c.getValue().akcija().getNaziv()));
        colPodrucje.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().podrucje() == null ? "" : c.getValue().podrucje().getNaziv()));
        colOpis.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().opis()));
        // Dug opis se vidi cijeli u tooltipu.
        colOpis.setCellFactory(k -> new TableCell<>() {
            @Override
            protected void updateItem(String tekst, boolean prazno) {
                super.updateItem(tekst, prazno);
                setText(prazno ? null : tekst);
                setTooltip(prazno || tekst == null ? null : new Tooltip(tekst));
            }
        });

        cbPodrucje.valueProperty().addListener((o, s, n) -> prikazi());
        cbKorisnik.valueProperty().addListener((o, s, n) -> prikazi());
        prikazi();
    }

    @FXML
    private void onPrikazi() {
        prikazi();
    }

    @FXML
    private void onOsvjezi() {
        prikazi();
    }

    @FXML
    private void onOcisti() {
        dpOd.setValue(null);
        dpDo.setValue(null);
        txtTrazi.clear();
        cbKorisnik.getSelectionModel().selectFirst();
        cbPodrucje.getSelectionModel().selectFirst();
        prikazi();
    }

    private void prikazi() {
        AuditFilter filter = new AuditFilter(dpOd.getValue(), dpDo.getValue(),
                vrijednost(cbPodrucje), vrijednost(cbKorisnik), txtTrazi.getText());
        try {
            List<AuditZapis> redovi = auditService.pretrazi(filter);
            tabela.getItems().setAll(redovi);
            lblBroj.setText(redovi.size() >= AuditService.MAX_REDOVA
                    ? "Prikazano posljednjih " + AuditService.MAX_REDOVA + " promjena. Za starije suzite filter."
                    : "Promjena: " + redovi.size());
        } catch (ValidacijaException e) {
            AlertUtil.warn(NASLOV, String.join("\n", e.getGreske().values()));
        } catch (RuntimeException e) {
            AlertUtil.error(NASLOV, "Historija se ne može učitati: " + e.getMessage());
        }
    }

    private static <T> T vrijednost(ComboBox<Opcija<T>> cb) {
        return cb.getValue() == null ? null : cb.getValue().vrijednost();
    }
}
