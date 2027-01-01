package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.ListaCekanja;
import ba.sczenica.esekretar.model.RedListeCekanja;
import ba.sczenica.esekretar.model.SobeSazetak;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.VrstaIzvjestaja;
import ba.sczenica.esekretar.report.FormatIzvoza;
import ba.sczenica.esekretar.service.AkademskaGodinaService;
import ba.sczenica.esekretar.service.CijenaService;
import ba.sczenica.esekretar.service.IzvjestajService;
import ba.sczenica.esekretar.service.ListaCekanjaService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.ValidacijaException;
import ba.sczenica.esekretar.ui.AlertUtil;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;

/**
 * Ekran "Lista čekanja" (D05-04, FR-10) za aktivnu AG: tabovi na listi / primljeni naknadno / odbijeni,
 * filter po spolu, sažetak slobodnih mjesta, Primi i Odbij po redu, izmjena bodova dvoklikom.
 */
public class ListaCekanjaController {

    private static final String NASLOV = "Lista čekanja";
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy.");

    private final ListaCekanjaService listaService;
    private final AkademskaGodinaService godinaService;
    private final CijenaService cijenaService;
    private final IzvjestajService izvjestajService;

    private Consumer<Long> naOtvoriStudenta = id -> { };
    private AkademskaGodina godina;
    private ListaCekanja lista = new ListaCekanja(List.of(), List.of(), List.of());

    @FXML private Label lblGodina;
    @FXML private ToggleGroup tabGrupa;
    @FXML private ToggleButton tglNaListi;
    @FXML private ToggleButton tglPrimljeni;
    @FXML private ToggleButton tglOdbijeni;
    @FXML private ComboBox<Opcija<Spol>> cbSpol;
    @FXML private Button btnPdf;
    @FXML private Button btnExcel;
    @FXML private Label lblNaListi;
    @FXML private Label lblNaListiSpol;
    @FXML private Label lblSlobodno;
    @FXML private Label lblSlobodnoSpol;
    @FXML private TableView<RedListeCekanja> tabela;
    @FXML private TableColumn<RedListeCekanja, Number> colRang;
    @FXML private TableColumn<RedListeCekanja, RedListeCekanja> colStudent;
    @FXML private TableColumn<RedListeCekanja, String> colFakultet;
    @FXML private TableColumn<RedListeCekanja, String> colGodina;
    @FXML private TableColumn<RedListeCekanja, RedListeCekanja> colBodovi;
    @FXML private TableColumn<RedListeCekanja, String> colPrijava;
    @FXML private TableColumn<RedListeCekanja, String> colSoba;
    @FXML private TableColumn<RedListeCekanja, String> colStatus;
    @FXML private TableColumn<RedListeCekanja, String> colPromjena;
    @FXML private TableColumn<RedListeCekanja, String> colRazlog;
    @FXML private TableColumn<RedListeCekanja, RedListeCekanja> colAkcije;
    @FXML private Label lblPrazno;

    public ListaCekanjaController(AppContext ctx) {
        this(ctx.listaCekanjaService(), ctx.akademskaGodinaService(), ctx.cijenaService(), ctx.izvjestajService());
    }

    public ListaCekanjaController(ListaCekanjaService listaService, AkademskaGodinaService godinaService,
                                  CijenaService cijenaService, IzvjestajService izvjestajService) {
        this.listaService = Objects.requireNonNull(listaService);
        this.godinaService = Objects.requireNonNull(godinaService);
        this.cijenaService = Objects.requireNonNull(cijenaService);
        this.izvjestajService = Objects.requireNonNull(izvjestajService);
    }

    public void setNaOtvoriStudenta(Consumer<Long> naOtvoriStudenta) {
        this.naOtvoriStudenta = Objects.requireNonNull(naOtvoriStudenta);
    }

    @FXML
    private void initialize() {
        cbSpol.setItems(FXCollections.observableArrayList(
                new Opcija<>("Spol: svi", null), new Opcija<>("Muški", Spol.M), new Opcija<>("Ženski", Spol.Z)));
        cbSpol.getSelectionModel().selectFirst();
        cbSpol.valueProperty().addListener((o, s, n) -> prikazi());
        // Jedan tab je uvijek izabran: klik na već izabran ne smije ga isključiti.
        tabGrupa.selectedToggleProperty().addListener((o, stari, novi) -> {
            if (novi == null) {
                tabGrupa.selectToggle(stari);
            } else {
                prikazi();
            }
        });

        pripremiKolone();
        tabela.setRowFactory(t -> {
            TableRow<RedListeCekanja> red = new TableRow<>();
            red.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !red.isEmpty()) {
                    naOtvoriStudenta.accept(red.getItem().studentId());
                }
            });
            return red;
        });
        tabela.setOnKeyPressed(e -> {
            RedListeCekanja r = tabela.getSelectionModel().getSelectedItem();
            if (e.getCode() == KeyCode.ENTER && r != null) {
                naOtvoriStudenta.accept(r.studentId());
            }
        });
        ucitaj();
    }

    @FXML
    private void onOsvjezi() {
        ucitaj();
    }

    @FXML
    private void onIzveziPdf() {
        izvezi(FormatIzvoza.PDF);
    }

    @FXML
    private void onIzveziExcel() {
        izvezi(FormatIzvoza.XLSX);
    }

    private void izvezi(FormatIzvoza format) {
        if (godina == null) {
            return;
        }
        IzvozFajla.izvezi(tabela.getScene().getWindow(), izvjestajService, format,
                () -> izvjestajService.generisi(VrstaIzvjestaja.LISTA_CEKANJA, godina.getId()),
                List.of(btnPdf, btnExcel));
    }

    private void ucitaj() {
        try {
            godina = godinaService.getAktivna();
        } catch (PoslovnoPraviloException e) {
            godina = null;
        }
        if (godina == null) {
            lblGodina.setText("");
            lblPrazno.setText("Nije postavljena aktivna akademska godina.");
            lista = new ListaCekanja(List.of(), List.of(), List.of());
            btnPdf.setDisable(true);
            btnExcel.setDisable(true);
        } else {
            lblGodina.setText("AG " + godina.getNaziv());
            lista = listaService.getLista(godina.getId());
            btnPdf.setDisable(false);
            btnExcel.setDisable(false);
        }
        osvjeziSazetak();
        prikazi();
    }

    private void osvjeziSazetak() {
        tglNaListi.setText("Na listi (" + lista.naListi().size() + ")");
        tglPrimljeni.setText("Primljeni naknadno (" + lista.primljeniNaknadno().size() + ")");
        tglOdbijeni.setText("Odbijeni (" + lista.odbijeni().size() + ")");
        lblNaListi.setText(String.valueOf(lista.naListi().size()));
        lblNaListiSpol.setText("(M " + lista.naListi(Spol.M) + " · Ž " + lista.naListi(Spol.Z) + ")");
        SobeSazetak s = listaService.getSlobodnaMjesta();
        lblSlobodno.setText(String.valueOf(s.slobodno()));
        lblSlobodnoSpol.setText("(M " + s.slobodnoMuska() + " · Ž " + s.slobodnoZenska() + ")");
    }

    private void prikazi() {
        boolean naListi = tglNaListi.isSelected();
        boolean primljeni = tglPrimljeni.isSelected();
        boolean odbijeni = tglOdbijeni.isSelected();
        List<RedListeCekanja> izvor = naListi ? lista.naListi()
                : primljeni ? lista.primljeniNaknadno() : lista.odbijeni();
        Spol spol = cbSpol.getValue() == null ? null : cbSpol.getValue().vrijednost();
        tabela.setItems(FXCollections.observableArrayList(
                izvor.stream().filter(r -> spol == null || r.spol() == spol).toList()));

        colRang.setVisible(naListi);
        colAkcije.setVisible(naListi);
        colSoba.setVisible(primljeni);
        colStatus.setVisible(primljeni);
        colPromjena.setVisible(!naListi);
        colRazlog.setVisible(odbijeni);
        if (godina != null) {
            lblPrazno.setText(naListi ? "Nema studenata na listi čekanja."
                    : primljeni ? "Niko još nije primljen sa liste čekanja." : "Nema odbijenih prijava.");
        }
    }

    // --- kolone ---

    private void pripremiKolone() {
        colRang.setCellValueFactory(c -> new ReadOnlyObjectWrapper<Number>(c.getValue().rang()));
        colStudent.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colStudent.setCellFactory(k -> new StudentCell());
        colFakultet.setCellValueFactory(c -> tekst(c.getValue().fakultet()));
        colGodina.setCellValueFactory(c -> tekst(c.getValue().godinaStudijaCiklus()));
        colBodovi.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colBodovi.setCellFactory(k -> new BodoviCell());
        colPrijava.setCellValueFactory(c -> tekst(UnosFormat.datum(c.getValue().datumPrijave())));
        colSoba.setCellValueFactory(c -> tekst(c.getValue().soba() == null ? "—" : c.getValue().soba()));
        colStatus.setCellValueFactory(c -> tekst(c.getValue().status().getOpis()));
        colPromjena.setCellValueFactory(c -> tekst(c.getValue().promjenaStatusa() == null ? ""
                : DATUM.format(c.getValue().promjenaStatusa())));
        colRazlog.setCellValueFactory(c -> tekst(c.getValue().razlogOdbijanja()));
        colAkcije.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colAkcije.setCellFactory(k -> new AkcijeCell());
    }

    /** Ime studenta i bedž spola (M plavo, Ž roze) kao u mockupu. */
    private static final class StudentCell extends TableCell<RedListeCekanja, RedListeCekanja> {
        private final Label spol = new Label();

        StudentCell() {
            setContentDisplay(ContentDisplay.RIGHT);
            setGraphicTextGap(8);
        }

        @Override
        protected void updateItem(RedListeCekanja r, boolean prazno) {
            super.updateItem(r, prazno);
            if (prazno || r == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            setText(r.getPunoIme());
            spol.setText(r.spol().getOznaka());
            spol.getStyleClass().setAll("label", "lc-spol", r.spol() == Spol.M ? "lc-spol-m" : "lc-spol-z");
            setGraphic(spol);
        }
    }

    /** Bodovi; dvoklik na listi otvara izmjenu (izmjena ranga, SRS §4.2). */
    private final class BodoviCell extends TableCell<RedListeCekanja, RedListeCekanja> {
        BodoviCell() {
            setAlignment(Pos.CENTER_RIGHT);
            setOnMouseClicked(e -> {
                RedListeCekanja r = getItem();
                if (e.getClickCount() == 2 && r != null && r.naListi()) {
                    // Da dvoklik ne otvori i karticu studenta (handler reda).
                    e.consume();
                    urediBodove(r);
                }
            });
        }

        @Override
        protected void updateItem(RedListeCekanja r, boolean prazno) {
            super.updateItem(r, prazno);
            getStyleClass().remove("lc-bodovi");
            if (prazno || r == null) {
                setText(null);
                return;
            }
            setText(r.bodovi() == null ? "—" : UnosFormat.iznos(r.bodovi()));
            if (r.naListi()) {
                getStyleClass().add("lc-bodovi");
            }
        }
    }

    private final class AkcijeCell extends TableCell<RedListeCekanja, RedListeCekanja> {
        private final Button primi = new Button("Primi");
        private final Button odbij = new Button("Odbij");
        private final HBox box = new HBox(6, primi, odbij);

        AkcijeCell() {
            primi.getStyleClass().add("accent");
            odbij.getStyleClass().add("danger");
            box.getStyleClass().add("lc-akcije");
            box.setAlignment(Pos.CENTER);
            primi.setOnAction(e -> primi(getItem()));
            odbij.setOnAction(e -> odbij(getItem()));
        }

        @Override
        protected void updateItem(RedListeCekanja r, boolean prazno) {
            super.updateItem(r, prazno);
            setGraphic(prazno || r == null ? null : box);
        }
    }

    // --- akcije ---

    private void primi(RedListeCekanja r) {
        if (r == null || godina == null) {
            return;
        }
        BigDecimal cijena;
        try {
            cijena = cijenaService.getCijena(godina.getId());
        } catch (PoslovnoPraviloException e) {
            cijena = null;
        }
        if (ZaduzenjeStudentaDijalogController.primiSaListe(tabela.getScene().getWindow(), listaService, r, godina,
                cijena)) {
            ucitaj();
        }
    }

    private void odbij(RedListeCekanja r) {
        if (r == null) {
            return;
        }
        String opis = r.getPunoIme() + " (" + r.spol().getOznaka() + ", rang " + r.rang() + ")";
        if (OdbijDijalogController.prikazi(tabela.getScene().getWindow(), opis, r.status(),
                razlog -> listaService.odbij(r.prijavaId(), razlog))) {
            ucitaj();
        }
    }

    private void urediBodove(RedListeCekanja r) {
        TextInputDialog d = new TextInputDialog(r.bodovi() == null ? "" : UnosFormat.iznos(r.bodovi()));
        d.initOwner(tabela.getScene().getWindow());
        d.setTitle(NASLOV);
        d.setHeaderText("Bodovi · " + r.getPunoIme() + " (rang " + r.rang() + ")");
        d.setContentText("Bodovi:");
        d.getDialogPane().getButtonTypes().setAll(AlertUtil.U_REDU, AlertUtil.ODUSTANI);
        d.showAndWait().ifPresent(unos -> {
            try {
                listaService.izmijeniBodove(r.prijavaId(), procitajBodove(unos));
                ucitaj();
                tabela.getItems().stream().filter(x -> x.prijavaId().equals(r.prijavaId())).findFirst()
                        .ifPresent(x -> {
                            tabela.getSelectionModel().select(x);
                            tabela.scrollTo(x);
                        });
            } catch (ValidacijaException | PoslovnoPraviloException e) {
                AlertUtil.warn(NASLOV, e.getMessage());
            }
        });
    }

    /** "41,50", "41.5" ili prazno (bez bodova). */
    static BigDecimal procitajBodove(String unos) {
        String t = unos == null ? "" : unos.strip();
        if (t.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(t.contains(",") ? t.replace(".", "").replace(',', '.') : t);
        } catch (NumberFormatException e) {
            throw new ValidacijaException("Bodovi moraju biti broj (npr. 41,50).");
        }
    }

    private static ReadOnlyStringWrapper tekst(String s) {
        return new ReadOnlyStringWrapper(s == null ? "" : s);
    }
}
