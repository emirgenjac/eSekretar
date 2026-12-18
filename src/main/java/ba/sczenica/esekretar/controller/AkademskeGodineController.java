package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.AkademskaGodinaPregled;
import ba.sczenica.esekretar.model.CijenaSmjestaja;
import ba.sczenica.esekretar.model.StatusAkademskeGodine;
import ba.sczenica.esekretar.service.AkademskaGodinaService;
import ba.sczenica.esekretar.service.CijenaService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.ValidacijaException;
import ba.sczenica.esekretar.ui.AlertUtil;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/**
 * Ekran "Akademske godine i cijena" (D06-08, FR-04). Zove samo servise.
 * Kreira ga controller factory iz AppContext-a (konstruktor s AppContext-om).
 */
public class AkademskeGodineController {

    private final AkademskaGodinaService godinaService;
    private final CijenaService cijenaService;

    /** Poziva se nakon promjene aktivne AG, da glavni prozor osvježi sesiju i header. */
    private Runnable onAktivnaPromijenjena = () -> { };
    /** Otvara ekran Prenos (Emin, M-04); dok nije postavljen, dugme je onemogućeno. */
    private Runnable onPrenos;

    @FXML
    private TableView<AkademskaGodinaPregled> tabela;
    @FXML
    private TableColumn<AkademskaGodinaPregled, String> colNaziv;
    @FXML
    private TableColumn<AkademskaGodinaPregled, String> colPeriod;
    @FXML
    private TableColumn<AkademskaGodinaPregled, String> colCijena;
    @FXML
    private TableColumn<AkademskaGodinaPregled, StatusAkademskeGodine> colStatus;
    @FXML
    private TableColumn<AkademskaGodinaPregled, Number> colPrijave;
    @FXML
    private Button btnAktivna;
    @FXML
    private Button btnPrenos;
    @FXML
    private Button btnObrisi;
    @FXML
    private VBox formaCijene;
    @FXML
    private Label lblNaslovCijene;
    @FXML
    private TextField txtIznos;
    @FXML
    private TextField txtBrojOdluke;
    @FXML
    private DatePicker dpDatumOdluke;
    @FXML
    private Label lblVaziOd;
    @FXML
    private Label lblPoruka;
    @FXML
    private Button btnSacuvaj;

    private static final String NASLOV = "Akademske godine";

    public AkademskeGodineController(AppContext appContext) {
        this(appContext.akademskaGodinaService(), appContext.cijenaService());
    }

    public AkademskeGodineController(AkademskaGodinaService godinaService, CijenaService cijenaService) {
        this.godinaService = Objects.requireNonNull(godinaService);
        this.cijenaService = Objects.requireNonNull(cijenaService);
    }

    public void setOnAktivnaPromijenjena(Runnable r) {
        this.onAktivnaPromijenjena = Objects.requireNonNull(r);
    }

    public void setOnPrenos(Runnable r) {
        this.onPrenos = r;
        btnPrenos.setDisable(r == null);
    }

    @FXML
    private void initialize() {
        colNaziv.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().godina().getNaziv()));
        colPeriod.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                UnosFormat.datum(c.getValue().godina().getDatumOd()) + " – "
                        + UnosFormat.datum(c.getValue().godina().getDatumDo())));
        colCijena.setCellValueFactory(c -> new ReadOnlyStringWrapper(UnosFormat.km(c.getValue().iznos())));
        colStatus.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().status()));
        colStatus.setCellFactory(k -> new StatusCell());
        colPrijave.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().brojPrijava()));
        tabela.setRowFactory(t -> new TableRow<>() {
            @Override
            protected void updateItem(AkademskaGodinaPregled red, boolean prazan) {
                super.updateItem(red, prazan);
                getStyleClass().remove("aktivni-red");
                if (!prazan && red != null && red.status() == StatusAkademskeGodine.AKTIVNA) {
                    getStyleClass().add("aktivni-red");
                }
            }
        });
        UnosFormat.postaviDatum(dpDatumOdluke);
        tabela.getSelectionModel().selectedItemProperty().addListener((obs, s, red) -> popuniFormu(red));
        btnPrenos.setDisable(true);
        osvjezi(null);
    }

    @FXML
    private void onNova() {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/view/nova-akademska-godina.fxml"));
        Parent forma;
        try {
            forma = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        NovaAkademskaGodinaController unos = loader.getController();
        unos.postavi(godinaService.predloziNovu(), cijenaService.getPredlozenaCijena());

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Nova akademska godina");
        if (tabela.getScene() != null) {
            dialog.initOwner(tabela.getScene().getWindow());
        }
        dialog.getDialogPane().setContent(forma);
        ButtonType kreiraj = new ButtonType("Kreiraj", ButtonType.OK.getButtonData());
        dialog.getDialogPane().getButtonTypes().addAll(kreiraj, AlertUtil.ODUSTANI);

        Long[] novaId = new Long[1];
        Button ok = (Button) dialog.getDialogPane().lookupButton(kreiraj);
        ok.addEventFilter(ActionEvent.ACTION, e -> {
            try {
                novaId[0] = godinaService.kreirajSaCijenom(unos.getGodina(), unos.getIznos(),
                        unos.getDatumOdluke(), unos.getBrojOdluke());
            } catch (ValidacijaException | PoslovnoPraviloException ex) {
                unos.prikaziGresku(ex.getMessage());
                e.consume();
            }
        });
        dialog.showAndWait()
                .filter(kreiraj::equals)
                .ifPresent(b -> osvjezi(novaId[0]));
    }

    @FXML
    private void onPostaviAktivnu() {
        AkademskaGodinaPregled red = tabela.getSelectionModel().getSelectedItem();
        if (red == null) {
            return;
        }
        String naziv = red.godina().getNaziv();
        if (!AlertUtil.confirm(NASLOV, "Postaviti AG " + naziv + " kao aktivnu? Svi ekrani će raditi s ovom godinom.")) {
            return;
        }
        try {
            godinaService.postaviAktivnu(red.godina().getId());
            osvjezi(red.godina().getId());
            onAktivnaPromijenjena.run();
        } catch (PoslovnoPraviloException e) {
            AlertUtil.error(NASLOV, e.getMessage());
        }
    }

    @FXML
    private void onPrenos() {
        if (onPrenos != null) {
            onPrenos.run();
        }
    }

    @FXML
    private void onObrisi() {
        AkademskaGodinaPregled red = tabela.getSelectionModel().getSelectedItem();
        if (red == null || !AlertUtil.confirm(NASLOV, "Obrisati AG " + red.godina().getNaziv() + " i njenu cijenu?")) {
            return;
        }
        try {
            godinaService.obrisi(red.godina().getId());
            osvjezi(null);
        } catch (PoslovnoPraviloException e) {
            AlertUtil.error(NASLOV, e.getMessage());
        }
    }

    @FXML
    private void onSacuvaj() {
        AkademskaGodinaPregled red = tabela.getSelectionModel().getSelectedItem();
        if (red == null) {
            return;
        }
        try {
            BigDecimal iznos = UnosFormat.parseIznos(txtIznos.getText());
            LocalDate datumOdluke = UnosFormat.datumIliGreska(dpDatumOdluke,
                    "Datum odluke nije ispravan (npr. 15.09.2026.).");
            cijenaService.postaviCijenu(red.godina().getId(), iznos, datumOdluke, txtBrojOdluke.getText());
            osvjezi(red.godina().getId());
            poruka("Cijena za AG " + red.godina().getNaziv() + " je sačuvana.", true);
        } catch (ValidacijaException | PoslovnoPraviloException e) {
            poruka(e.getMessage(), false);
        }
    }

    /** Ponovo učitava tabelu i bira zadanu AG (ili prvu u pripremi, pa aktivnu). */
    private void osvjezi(Long izaberiId) {
        tabela.getItems().setAll(godinaService.getPregled());
        AkademskaGodinaPregled izbor = tabela.getItems().stream()
                .filter(r -> r.godina().getId().equals(izaberiId))
                .findFirst()
                .or(() -> tabela.getItems().stream().filter(r -> r.status() == StatusAkademskeGodine.U_PRIPREMI).findFirst())
                .or(() -> tabela.getItems().stream().filter(r -> r.status() == StatusAkademskeGodine.AKTIVNA).findFirst())
                .orElse(null);
        tabela.getSelectionModel().select(izbor);
        if (izbor == null) {
            popuniFormu(null);
        }
    }

    private void popuniFormu(AkademskaGodinaPregled red) {
        sakrijPoruku();
        boolean ima = red != null;
        formaCijene.setDisable(!ima);
        btnAktivna.setDisable(!ima || red.status() == StatusAkademskeGodine.AKTIVNA);
        btnObrisi.setDisable(!ima || red.status() == StatusAkademskeGodine.AKTIVNA || red.brojPrijava() > 0);
        if (!ima) {
            lblNaslovCijene.setText("Cijena smještaja");
            txtIznos.clear();
            txtBrojOdluke.clear();
            dpDatumOdluke.setValue(null);
            lblVaziOd.setText("");
            return;
        }
        AkademskaGodina g = red.godina();
        CijenaSmjestaja c = red.cijena();
        lblNaslovCijene.setText("Cijena smještaja — AG " + g.getNaziv());
        txtIznos.setText(c == null ? UnosFormat.iznos(cijenaService.getPredlozenaCijena()) : UnosFormat.iznos(c.getIznos()));
        txtBrojOdluke.setText(c == null || c.getBrojOdluke() == null ? "" : c.getBrojOdluke());
        dpDatumOdluke.setValue(c == null ? null : c.getDatumOdluke());
        lblVaziOd.setText(UnosFormat.datum(g.getDatumOd()) + " (početak AG)");

        boolean izmjenjiva = red.cijenaIzmjenjiva();
        txtIznos.setEditable(izmjenjiva);
        txtBrojOdluke.setEditable(izmjenjiva);
        dpDatumOdluke.setDisable(!izmjenjiva);
        btnSacuvaj.setDisable(!izmjenjiva);
        if (!izmjenjiva) {
            poruka("AG je " + red.status().getOpis() + ", pa se cijena ne može mijenjati.", false);
            lblPoruka.getStyleClass().remove("poruka");
            lblPoruka.getStyleClass().add("prigusen");
        }
    }

    private void poruka(String tekst, boolean uspjeh) {
        lblPoruka.getStyleClass().removeAll("uspjeh", "prigusen");
        if (!lblPoruka.getStyleClass().contains("poruka")) {
            lblPoruka.getStyleClass().add("poruka");
        }
        if (uspjeh) {
            lblPoruka.getStyleClass().add("uspjeh");
        }
        lblPoruka.setText(tekst);
        lblPoruka.setManaged(true);
        lblPoruka.setVisible(true);
    }

    private void sakrijPoruku() {
        lblPoruka.setManaged(false);
        lblPoruka.setVisible(false);
    }

    /** Status kao "bedž" (D06-08): aktivna zeleno, u pripremi žuto, zatvorena sivo. */
    private static final class StatusCell extends TableCell<AkademskaGodinaPregled, StatusAkademskeGodine> {
        @Override
        protected void updateItem(StatusAkademskeGodine status, boolean prazan) {
            super.updateItem(status, prazan);
            if (prazan || status == null) {
                setGraphic(null);
                return;
            }
            Label bedz = new Label(status.getOpis());
            bedz.getStyleClass().addAll("status", "status-" + status.name().toLowerCase());
            setGraphic(bedz);
        }
    }
}
