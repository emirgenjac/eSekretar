package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Kanton;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.MjesecUplate;
import ba.sczenica.esekretar.model.Mjeseci;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.PrijavaStatusHistorija;
import ba.sczenica.esekretar.model.Smjestaj;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.StanarSobe;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TelefonRoditelja;
import ba.sczenica.esekretar.report.FormatIzvoza;
import ba.sczenica.esekretar.service.AkademskaGodinaService;
import ba.sczenica.esekretar.service.CijenaService;
import ba.sczenica.esekretar.service.KarticaStudentaService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.PrijavaService;
import ba.sczenica.esekretar.service.SmjestajService;
import ba.sczenica.esekretar.service.SobaService;
import ba.sczenica.esekretar.service.StudentService;
import ba.sczenica.esekretar.service.UplataService;
import ba.sczenica.esekretar.service.ValidacijaException;
import ba.sczenica.esekretar.ui.AlertUtil;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

/**
 * Novi student i kartica studenta (D05-02) s prijavom za aktivnu AG (D05-03). Zove samo servise.
 * Status prijave se ne upisuje rukom: ovdje ga mijenjaju samo dugmad "Stavi na listu čekanja" i "Odbij" (M-03),
 * a ostalo lista čekanja i smještaj (N-03). Svaka promjena ide kroz PrijavaService u historiju.
 */
public class StudentFormaController {

    private static final String NASLOV = "Student";
    private static final DateTimeFormatter VRIJEME = DateTimeFormatter.ofPattern("dd.MM.yyyy. HH:mm");
    private static final int MAX_PRIJEDLOGA_OPCINE = 8;
    private static final List<String> REDOSLIJED_POLJA = List.of("prezime", "ime", "imeRoditelja", "spol", "jmbg",
            "brojLicne", "opcina", "adresa", "telefon", "email", "telefoniRoditelja", "drzava", "brojPasosa",
            "programRazmjene", "boravak",
            "napomena", "fakultet", "godinaStudijaCiklus", "trajanjeStudija", "godinaUpisa", "datumPrijave",
            "brojUgovora", "brojKartice", "bodovi", "napomenaPrijave");

    private final StudentService studentService;
    private final PrijavaService prijavaService;
    private final AkademskaGodinaService godinaService;
    /** Uplate (N-04); {@code null} sakrije tab Uplate. */
    private final UplataService uplataService;
    /** Smještaj na kartici (N-03, spojeno u Z-01); {@code null} sakrije tab Smještaj. */
    private SmjestajService smjestajService;
    private SobaService sobaService;
    private CijenaService cijenaService;
    private KarticaStudentaService karticaStudentaService;
    private Smjestaj aktivniSmjestaj;

    private Runnable onNazad = () -> { };
    /** Student kako je učitan; čuva i polja kojih nema na ovoj formi (strani student, M-02). */
    private Student student;
    private Prijava prijava;
    private AkademskaGodina godina;
    private Long postojeciStudentId;
    /** Polja prijave kako su zadnji put učitana; po njima se vidi ima li nesnimljenih izmjena. */
    private List<String> ucitanaPoljaPrijave = List.of();
    private List<String> opcine = List.of();
    private final ContextMenu prijedloziOpcine = new ContextMenu();
    private final Map<String, Node> poljaZaGreske = new HashMap<>();

    @FXML
    private Button btnNazad;
    @FXML
    private Label lblNaslov;
    @FXML
    private Label lblStatus;
    @FXML
    private Label lblPoruka;
    @FXML
    private Button btnObrisi;
    @FXML
    private Button btnPdfKartica;
    @FXML
    private Button btnSnimi;
    @FXML
    private Button btnSnimiIPrijava;
    @FXML
    private TabPane tabovi;
    @FXML
    private Tab tabLicni;
    @FXML
    private Tab tabPrijava;
    @FXML
    private Tab tabUplate;
    @FXML
    private Tab tabSmjestaj;
    @FXML
    private Label lblSmjestajNaslov;
    @FXML
    private Label lblSmjestajNapomena;
    @FXML
    private Button btnZaduzi;
    @FXML
    private Button btnPremjesti;
    @FXML
    private Button btnRazduzi;
    @FXML
    private TableView<RedSmjestaja> tblSmjestaj;
    @FXML
    private TableColumn<RedSmjestaja, String> colSmjSoba;
    @FXML
    private TableColumn<RedSmjestaja, String> colSmjOd;
    @FXML
    private TableColumn<RedSmjestaja, String> colSmjDo;
    @FXML
    private TableColumn<RedSmjestaja, String> colSmjRazlog;
    @FXML
    private TableColumn<RedSmjestaja, String> colSmjNapomena;
    @FXML
    private Label lblUplateNaslov;
    @FXML
    private Label lblUplateDug;
    @FXML
    private Button btnUnesiUplatu;
    @FXML
    private TableView<MjesecUplate> tblUplate;
    @FXML
    private TableColumn<MjesecUplate, String> colUplMjesec;
    @FXML
    private TableColumn<MjesecUplate, String> colUplObaveza;
    @FXML
    private TableColumn<MjesecUplate, String> colUplUplaceno;
    @FXML
    private TableColumn<MjesecUplate, String> colUplDatum;
    @FXML
    private TableColumn<MjesecUplate, String> colUplPriznanica;

    @FXML
    private TextField txtPrezime;
    @FXML
    private TextField txtIme;
    @FXML
    private TextField txtImeRoditelja;
    @FXML
    private ComboBox<Spol> cbSpol;
    @FXML
    private TextField txtJmbg;
    @FXML
    private HBox boxJmbgPostoji;
    @FXML
    private Label lblJmbgPostoji;
    @FXML
    private TextField txtBrojLicne;
    @FXML
    private ComboBox<Kanton> cbKanton;
    @FXML
    private TextField txtOpcina;
    @FXML
    private TextField txtAdresa;
    @FXML
    private TextField txtTelefon;
    @FXML
    private TextField txtEmail;
    @FXML
    private VBox boxTelefoni;
    @FXML
    private TextField txtNapomena;
    @FXML
    private CheckBox chkStrani;
    @FXML
    private GridPane gridStrani;
    @FXML
    private TextField txtDrzava;
    @FXML
    private TextField txtPasos;
    @FXML
    private TextField txtProgram;
    @FXML
    private HBox boxBoravak;
    @FXML
    private DatePicker dpBoravakOd;
    @FXML
    private DatePicker dpBoravakDo;

    @FXML
    private ImageView imgFoto;
    @FXML
    private Label lblNemaFoto;
    @FXML
    private Button btnDodajFoto;
    @FXML
    private Button btnUkloniFoto;
    @FXML
    private Label lblFotoNapomena;

    @FXML
    private Label lblPrijavaNaslov;
    @FXML
    private Button btnDodajPrijavu;
    @FXML
    private VBox formaPrijave;
    @FXML
    private ComboBox<String> cbFakultet;
    @FXML
    private TextField txtGodinaCiklus;
    @FXML
    private TextField txtTrajanje;
    @FXML
    private TextField txtGodinaUpisa;
    @FXML
    private DatePicker dpDatumPrijave;
    @FXML
    private TextField txtUgovor;
    @FXML
    private TextField txtKartica;
    @FXML
    private TextField txtBodovi;
    @FXML
    private CheckBox chkLjekarsko;
    @FXML
    private CheckBox chkFakultetsko;
    @FXML
    private TextField txtNapomenaPrijave;
    @FXML
    private Button btnSnimiPrijavu;
    @FXML
    private Button btnStaviNaListu;
    @FXML
    private Button btnOdbij;
    @FXML
    private TableView<PrijavaStatusHistorija> tblHistorija;
    @FXML
    private TableColumn<PrijavaStatusHistorija, String> colHistDatum;
    @FXML
    private TableColumn<PrijavaStatusHistorija, String> colHistPromjena;
    @FXML
    private TableColumn<PrijavaStatusHistorija, String> colHistNapomena;
    @FXML
    private TableView<Prijava> tblPrijave;
    @FXML
    private TableColumn<Prijava, String> colPrijAg;
    @FXML
    private TableColumn<Prijava, String> colPrijStatus;
    @FXML
    private TableColumn<Prijava, String> colPrijFakultet;

    public StudentFormaController(AppContext appContext) {
        this(appContext.studentService(), appContext.prijavaService(), appContext.akademskaGodinaService(),
                appContext.uplataService());
        this.smjestajService = appContext.smjestajService();
        this.sobaService = appContext.sobaService();
        this.cijenaService = appContext.cijenaService();
        this.karticaStudentaService = appContext.karticaStudentaService();
    }

    public StudentFormaController(StudentService studentService, PrijavaService prijavaService,
                                  AkademskaGodinaService godinaService) {
        this(studentService, prijavaService, godinaService, null);
    }

    public StudentFormaController(StudentService studentService, PrijavaService prijavaService,
                                  AkademskaGodinaService godinaService, UplataService uplataService) {
        this.studentService = Objects.requireNonNull(studentService);
        this.prijavaService = Objects.requireNonNull(prijavaService);
        this.godinaService = Objects.requireNonNull(godinaService);
        this.uplataService = uplataService;
    }

    public void setOnNazad(Runnable onNazad) {
        this.onNazad = Objects.requireNonNull(onNazad);
    }

    /** Kad se kartica otvori s drugog ekrana (npr. lista čekanja), dugme nazad nosi njegovo ime. */
    public void setOnNazad(String ekran, Runnable onNazad) {
        setOnNazad(onNazad);
        btnNazad.setText("← " + ekran);
    }

    @FXML
    private void initialize() {
        cbSpol.setItems(FXCollections.observableArrayList(Spol.values()));
        UnosFormat.postaviDatum(dpDatumPrijave);
        UnosFormat.postaviDatum(dpBoravakOd);
        UnosFormat.postaviDatum(dpBoravakDo);
        gridStrani.disableProperty().bind(chkStrani.selectedProperty().not());
        pripremiUplate();
        colSmjSoba.setCellValueFactory(c -> tekst(c.getValue().soba()));
        colSmjOd.setCellValueFactory(c -> tekst(UnosFormat.datum(c.getValue().od())));
        colSmjDo.setCellValueFactory(c -> tekst(UnosFormat.datum(c.getValue().doDatuma())));
        colSmjRazlog.setCellValueFactory(c -> tekst(c.getValue().razlog()));
        colSmjNapomena.setCellValueFactory(c -> tekst(c.getValue().napomena()));

        colHistDatum.setCellValueFactory(c -> tekst(c.getValue().getKreirano() == null ? ""
                : VRIJEME.format(c.getValue().getKreirano())));
        colHistPromjena.setCellValueFactory(c -> tekst(
                (c.getValue().getStariStatus() == null ? "—" : c.getValue().getStariStatus().getOpis())
                        + " → " + c.getValue().getNoviStatus().getOpis()));
        colHistNapomena.setCellValueFactory(c -> tekst(c.getValue().getNapomena()));
        colPrijAg.setCellValueFactory(c -> tekst(c.getValue().getNazivGodine()));
        colPrijStatus.setCellValueFactory(c -> tekst(c.getValue().getStatus().getOpis()));
        colPrijFakultet.setCellValueFactory(c -> tekst(c.getValue().getFakultet()));

        txtOpcina.textProperty().addListener((o, s, n) -> ponudiOpcine(n));
        txtOpcina.focusedProperty().addListener((o, s, fokus) -> {
            if (!fokus) {
                prijedloziOpcine.hide();
            }
        });
        txtJmbg.focusedProperty().addListener((o, s, fokus) -> {
            if (!fokus) {
                provjeriJmbg();
            }
        });

        poljaZaGreske.putAll(Map.ofEntries(
                Map.entry("prezime", txtPrezime), Map.entry("ime", txtIme),
                Map.entry("imeRoditelja", txtImeRoditelja), Map.entry("spol", cbSpol),
                Map.entry("jmbg", txtJmbg), Map.entry("brojLicne", txtBrojLicne), Map.entry("adresa", txtAdresa),
                Map.entry("opcina", txtOpcina), Map.entry("telefon", txtTelefon), Map.entry("email", txtEmail),
                Map.entry("napomena", txtNapomena), Map.entry("telefoniRoditelja", boxTelefoni),
                Map.entry("drzava", txtDrzava), Map.entry("brojPasosa", txtPasos),
                Map.entry("programRazmjene", txtProgram), Map.entry("boravak", boxBoravak),
                Map.entry("fakultet", cbFakultet), Map.entry("godinaStudijaCiklus", txtGodinaCiklus),
                Map.entry("trajanjeStudija", txtTrajanje), Map.entry("godinaUpisa", txtGodinaUpisa),
                Map.entry("datumPrijave", dpDatumPrijave), Map.entry("brojUgovora", txtUgovor),
                Map.entry("brojKartice", txtKartica), Map.entry("bodovi", txtBodovi),
                Map.entry("napomenaPrijave", txtNapomenaPrijave)));
    }

    /** Otvara karticu postojećeg studenta ili praznu formu (studentId == null). */
    public void otvori(Long studentId) {
        try {
            godina = godinaService.getAktivna();
        } catch (PoslovnoPraviloException e) {
            godina = null;
        }
        cbKanton.setItems(FXCollections.observableArrayList(studentService.getKantoni()));
        cbFakultet.setItems(FXCollections.observableArrayList(studentService.getFakultetiPrijedlozi()));
        opcine = studentService.getOpcine();
        ocistiGreske();
        sakrijPoruku();

        student = studentId == null ? new Student() : studentService.getStudent(studentId);
        popuniStudenta();
        boolean nov = student.getId() == null;
        lblNaslov.setText(nov ? "Novi student" : student.getPunoIme());
        btnObrisi.setVisible(!nov);
        btnObrisi.setManaged(!nov);
        boolean pdf = !nov && karticaStudentaService != null;
        btnPdfKartica.setVisible(pdf);
        btnPdfKartica.setManaged(pdf);
        btnSnimiIPrijava.setVisible(nov);
        btnSnimiIPrijava.setManaged(nov);
        tabPrijava.setDisable(nov);
        tabPrijava.setText(godina == null ? "Prijava" : "Prijava " + godina.getNaziv());
        prikaziFotografiju();
        ucitajPrijavu();
        if (nov) {
            tabovi.getSelectionModel().select(tabLicni);
            txtPrezime.requestFocus();
        }
    }

    // --- lični podaci ---

    private void popuniStudenta() {
        txtPrezime.setText(student.getPrezime());
        txtIme.setText(student.getIme());
        txtImeRoditelja.setText(student.getImeRoditelja());
        cbSpol.setValue(student.getSpol());
        txtJmbg.setText(student.getJmbg());
        txtBrojLicne.setText(student.getBrojLicne());
        cbKanton.setValue(cbKanton.getItems().stream()
                .filter(k -> k.getId().equals(student.getKantonId())).findFirst().orElse(null));
        txtOpcina.setText(student.getOpcina());
        prijedloziOpcine.hide();
        txtAdresa.setText(student.getAdresa());
        txtTelefon.setText(student.getTelefon());
        txtEmail.setText(student.getEmail());
        txtNapomena.setText(student.getNapomena());
        chkStrani.setSelected(student.isStrani());
        txtDrzava.setText(student.getDrzava());
        txtPasos.setText(student.getBrojPasosa());
        txtProgram.setText(student.getProgramRazmjene());
        postaviDatum(dpBoravakOd, student.getBoravakOd());
        postaviDatum(dpBoravakDo, student.getBoravakDo());
        boxTelefoni.getChildren().clear();
        for (TelefonRoditelja t : student.getTelefoniRoditelja()) {
            dodajRedTelefona(t.getOpis(), t.getBroj());
        }
        if (student.getTelefoniRoditelja().isEmpty()) {
            dodajRedTelefona(null, null);
        }
        boxJmbgPostoji.setVisible(false);
        boxJmbgPostoji.setManaged(false);
    }

    private void procitajStudenta() {
        student.setPrezime(txtPrezime.getText());
        student.setIme(txtIme.getText());
        student.setImeRoditelja(txtImeRoditelja.getText());
        student.setSpol(cbSpol.getValue());
        student.setJmbg(txtJmbg.getText());
        student.setBrojLicne(txtBrojLicne.getText());
        student.setKantonId(cbKanton.getValue() == null ? null : cbKanton.getValue().getId());
        student.setOpcina(txtOpcina.getText());
        student.setAdresa(txtAdresa.getText());
        student.setTelefon(txtTelefon.getText());
        student.setEmail(txtEmail.getText());
        student.setNapomena(txtNapomena.getText());
        student.setStrani(chkStrani.isSelected());
        student.setDrzava(txtDrzava.getText());
        student.setBrojPasosa(txtPasos.getText());
        student.setProgramRazmjene(txtProgram.getText());
        student.setBoravakOd(UnosFormat.datumIz(dpBoravakOd));
        student.setBoravakDo(UnosFormat.datumIz(dpBoravakDo));
        List<TelefonRoditelja> telefoni = new ArrayList<>();
        for (Node red : boxTelefoni.getChildren()) {
            HBox h = (HBox) red;
            telefoni.add(new TelefonRoditelja(((TextField) h.getChildren().get(0)).getText(),
                    ((TextField) h.getChildren().get(1)).getText()));
        }
        student.setTelefoniRoditelja(telefoni);
    }

    @FXML
    private void onDodajTelefon() {
        dodajRedTelefona(null, null);
    }

    private void dodajRedTelefona(String opis, String broj) {
        TextField txtOpis = new TextField(opis);
        txtOpis.setPromptText("otac / majka");
        txtOpis.setPrefWidth(90);
        TextField txtBroj = new TextField(broj);
        txtBroj.setPromptText("061 234 567");
        HBox.setHgrow(txtBroj, Priority.ALWAYS);
        Button ukloni = new Button("✕");
        HBox red = new HBox(6, txtOpis, txtBroj, ukloni);
        red.setAlignment(Pos.CENTER_LEFT);
        ukloni.setOnAction(e -> boxTelefoni.getChildren().remove(red));
        boxTelefoni.getChildren().add(red);
    }

    /** Z-04 (FR-23): PDF kartica s podacima kako su snimljeni u bazi. */
    @FXML
    private void onPdfKartica() {
        if (karticaStudentaService == null || student == null || student.getId() == null) {
            return;
        }
        Long id = student.getId();
        IzvozFajla.snimi(btnPdfKartica.getScene().getWindow(), FormatIzvoza.PDF,
                KarticaStudentaService.nazivFajla(student, LocalDate.now()),
                fajl -> karticaStudentaService.izvezi(karticaStudentaService.pripremi(id), fajl),
                "Kartica je snimljena", List.of(btnPdfKartica));
    }

    @FXML
    private void onSnimi() {
        // Snimanje studenta ponovo učita karticu, pa bi izmjene na tabu Prijava nestale (BUGOVI.md 34).
        boolean saPrijavom = imaNesnimljenuPrijavu();
        if (saPrijavom && !snimiPrijavu()) {
            tabovi.getSelectionModel().select(tabPrijava);
            return;
        }
        if (snimiStudenta() && saPrijavom) {
            lblPoruka.setText(lblPoruka.getText().replaceFirst("Student je snimljen", "Student i prijava su snimljeni"));
        }
    }

    @FXML
    private void onSnimiIDodajPrijavu() {
        if (snimiStudenta()) {
            tabovi.getSelectionModel().select(tabPrijava);
            if (prijava == null && godina != null) {
                onDodajPrijavu();
            }
        }
    }

    /** true ako je student snimljen. */
    private boolean snimiStudenta() {
        ocistiGreske();
        procitajStudenta();
        if (student.isStrani() && (neispravanDatum(dpBoravakOd) || neispravanDatum(dpBoravakDo))) {
            prikaziGreske(Map.of("boravak", "Datum boravka nije ispravan (npr. 01.03.2027.)."));
            tabovi.getSelectionModel().select(tabLicni);
            return false;
        }
        boolean nov = student.getId() == null;
        try {
            Long id = nov ? studentService.kreiraj(student) : student.getId();
            if (!nov) {
                studentService.izmijeni(student);
            }
            otvori(id);
            boolean imaFoto = imgFoto.getImage() != null;
            poruka(imaFoto ? "Student je snimljen." : "Student je snimljen. Fotografija još nije dodana "
                    + "(obavezna po konkursu, može se dodati kasnije).", imaFoto ? "stu-uspjeh" : "stu-upozorenje");
            return true;
        } catch (ValidacijaException e) {
            prikaziGreske(e.getGreske());
            tabovi.getSelectionModel().select(tabLicni);
        } catch (PoslovnoPraviloException e) {
            AlertUtil.warn(NASLOV, e.getMessage());
        }
        return false;
    }

    @FXML
    private void onObrisi() {
        if (student.getId() == null || !AlertUtil.confirm(NASLOV, "Obrisati studenta " + student.getPunoIme()
                + "?\n\nBrišu se i sve njegove prijave, historija statusa i fotografija.")) {
            return;
        }
        try {
            studentService.obrisi(student.getId());
            onNazad.run();
        } catch (PoslovnoPraviloException e) {
            AlertUtil.warn(NASLOV, e.getMessage());
        }
    }

    @FXML
    private void onNazad() {
        onNazad.run();
    }

    private void provjeriJmbg() {
        Optional<Student> drugi = Optional.empty();
        String jmbg = txtJmbg.getText() == null ? "" : txtJmbg.getText().replace(" ", "");
        if (jmbg.matches("\\d{13}")) {
            drugi = studentService.findByJmbg(jmbg).filter(s -> !s.getId().equals(student.getId()));
        }
        postojeciStudentId = drugi.map(Student::getId).orElse(null);
        drugi.ifPresent(s -> lblJmbgPostoji.setText("Već postoji: " + s.getPunoIme() + "."));
        boxJmbgPostoji.setVisible(drugi.isPresent());
        boxJmbgPostoji.setManaged(drugi.isPresent());
    }

    @FXML
    private void onOtvoriPostojeceg() {
        if (postojeciStudentId != null) {
            otvori(postojeciStudentId);
        }
    }

    private void ponudiOpcine(String tekst) {
        if (!txtOpcina.isFocused() || tekst == null || tekst.isBlank()) {
            prijedloziOpcine.hide();
            return;
        }
        String t = tekst.strip().toLowerCase(Locale.ROOT);
        List<MenuItem> stavke = opcine.stream()
                .filter(o -> o.toLowerCase(Locale.ROOT).startsWith(t) && !o.equalsIgnoreCase(tekst.strip()))
                .limit(MAX_PRIJEDLOGA_OPCINE)
                .map(o -> {
                    MenuItem m = new MenuItem(o);
                    m.setOnAction(e -> {
                        txtOpcina.setText(o);
                        txtOpcina.positionCaret(o.length());
                        prijedloziOpcine.hide();
                    });
                    return m;
                })
                .toList();
        if (stavke.isEmpty()) {
            prijedloziOpcine.hide();
            return;
        }
        prijedloziOpcine.getItems().setAll(stavke);
        if (!prijedloziOpcine.isShowing() && txtOpcina.getScene() != null) {
            prijedloziOpcine.show(txtOpcina, Side.BOTTOM, 0, 0);
        }
    }

    // --- fotografija ---

    private void prikaziFotografiju() {
        boolean imaId = student.getId() != null;
        Optional<byte[]> foto = imaId ? studentService.getFotografija(student.getId()) : Optional.empty();
        imgFoto.setImage(foto.map(b -> new Image(new ByteArrayInputStream(b))).orElse(null));
        lblNemaFoto.setVisible(foto.isEmpty());
        btnDodajFoto.setDisable(!imaId);
        btnDodajFoto.setText(foto.isPresent() ? "Zamijeni…" : "Dodaj…");
        btnUkloniFoto.setDisable(foto.isEmpty());
        lblFotoNapomena.setText(imaId ? "Obavezna po konkursu, može i kasnije."
                : "Fotografija se dodaje kad je student snimljen.");
    }

    @FXML
    private void onDodajFoto() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Fotografija studenta");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Slike (JPG, PNG)",
                "*.jpg", "*.jpeg", "*.png", "*.JPG", "*.JPEG", "*.PNG"));
        File fajl = fc.showOpenDialog(btnDodajFoto.getScene().getWindow());
        if (fajl == null) {
            return;
        }
        try {
            studentService.snimiFotografiju(student.getId(), fajl.toPath());
            prikaziFotografiju();
            poruka("Fotografija je snimljena.", "stu-uspjeh");
        } catch (ValidacijaException | PoslovnoPraviloException e) {
            AlertUtil.warn(NASLOV, e.getMessage());
        }
    }

    @FXML
    private void onUkloniFoto() {
        if (AlertUtil.confirm(NASLOV, "Ukloniti fotografiju studenta " + student.getPunoIme() + "?")) {
            studentService.obrisiFotografiju(student.getId());
            prikaziFotografiju();
        }
    }

    // --- uplate za aktivnu AG (N-04, FR-12) ---

    private KarticaUplata karticaUplata;

    private void pripremiUplate() {
        colUplMjesec.setCellValueFactory(c -> new ReadOnlyStringWrapper(Mjeseci.rimski(c.getValue().mjesec())));
        colUplObaveza.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().imaObavezu() ? UnosFormat.iznos(c.getValue().obaveza()) : ""));
        colUplUplaceno.setCellValueFactory(c -> new ReadOnlyStringWrapper(switch (c.getValue().stanje()) {
            case PLACENO -> UnosFormat.iznos(c.getValue().uplaceno());
            case ZA_POVRAT -> UnosFormat.iznos(c.getValue().uplaceno()) + " (za povrat)";
            case NEPLACENO -> "0,00 (neplaćeno)";
            case NIJE_DOSPJELO -> "nije dospjelo";
            default -> "";
        }));
        colUplDatum.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().uplata() == null ? "" : UnosFormat.datum(c.getValue().uplata().getDatumUplate())));
        colUplPriznanica.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().uplata() == null || c.getValue().uplata().getBrojPriznanice() == null ? ""
                        : c.getValue().uplata().getBrojPriznanice()));
        tblUplate.setRowFactory(t -> {
            TableRow<MjesecUplate> red = new TableRow<>();
            red.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !red.isEmpty()) {
                    otvoriUnosUplate(red.getItem().broj());
                }
            });
            return red;
        });
    }

    /** Tab Uplate: kartica uplata prijave u aktivnoj AG (mjeseci u domu ili s uplatom). */
    private void ucitajUplate() {
        karticaUplata = null;
        tabUplate.setDisable(uplataService == null || prijava == null);
        if (uplataService == null) {
            return;
        }
        tabUplate.setText(godina == null ? "Uplate" : "Uplate " + godina.getNaziv());
        if (prijava != null) {
            try {
                karticaUplata = uplataService.getKarticaAkoImaSmjestaj(prijava.getId()).orElse(null);
            } catch (PoslovnoPraviloException e) {
                lblUplateNaslov.setText(e.getMessage());
            }
        }
        btnUnesiUplatu.setDisable(karticaUplata == null);
        if (karticaUplata == null) {
            tblUplate.getItems().clear();
            lblUplateDug.setText("");
            if (prijava != null) {
                lblUplateNaslov.setText("Student nije zadužen u sobu u ovoj akademskoj godini, pa nema uplata.");
            }
            return;
        }
        lblUplateNaslov.setText("Soba " + karticaUplata.soba() + " · cijena "
                + UnosFormat.km(karticaUplata.cijena()) + (karticaUplata.aktivan() ? "" : " · razdužen "
                + UnosFormat.datum(karticaUplata.datumRazduzenja())));
        lblUplateDug.setText("Dug na " + UnosFormat.datum(karticaUplata.stanjeNa()) + ": "
                + UnosFormat.km(karticaUplata.dug()) + (karticaUplata.neplaceniMjeseci().isEmpty() ? ""
                : " (" + Mjeseci.lista(karticaUplata.neplaceniMjeseci()) + ")")
                + (karticaUplata.imaZaPovrat() ? " · " + UplateController.tekstPovrata(karticaUplata) : ""));
        lblUplateDug.getStyleClass().removeAll("celija-dug", "celija-ok");
        lblUplateDug.getStyleClass().add(karticaUplata.isDuznik() ? "celija-dug" : "celija-ok");
        tblUplate.setItems(FXCollections.observableArrayList(karticaUplata.mjeseci().stream()
                .filter(m -> m.imaObavezu() || m.uplata() != null).toList()));
    }

    @FXML
    private void onUnesiUplatu() {
        MjesecUplate izabran = tblUplate.getSelectionModel().getSelectedItem();
        otvoriUnosUplate(izabran == null ? null : izabran.broj());
    }

    private void otvoriUnosUplate(Integer mjesec) {
        if (karticaUplata == null || godina == null) {
            return;
        }
        if (UnosUplateDijalogController.prikazi(tblUplate.getScene().getWindow(), uplataService, godina,
                List.of(karticaUplata), karticaUplata.prijavaId(), mjesec)) {
            ucitajUplate();
        }
    }

    // --- prijava za aktivnu AG ---

    private void ucitajPrijavu() {
        prijava = null;
        if (student.getId() != null && godina != null) {
            prijava = prijavaService.getPrijava(student.getId(), godina.getId()).orElse(null);
        }
        StudentPrikaz.bedz(lblStatus, prijava == null ? null : prijava.getStatus());
        tblPrijave.setItems(FXCollections.observableArrayList(
                student.getId() == null ? List.of() : prijavaService.getPrijaveStudenta(student.getId())));
        tblHistorija.setItems(FXCollections.observableArrayList(
                prijava == null ? List.of() : prijavaService.getHistorija(prijava.getId())));
        ucitajUplate();
        ucitajSmjestaj();
        StatusPrijave status = prijava == null ? null : prijava.getStatus();
        prikaziDugme(btnStaviNaListu, status == StatusPrijave.PRIJAVLJEN);
        prikaziDugme(btnOdbij, status != null && status.mozePreciU(StatusPrijave.ODBIJEN));

        if (godina == null) {
            lblPrijavaNaslov.setText("Nije postavljena aktivna akademska godina.");
            prikaziFormuPrijave(false);
            btnDodajPrijavu.setVisible(false);
            return;
        }
        if (prijava == null) {
            lblPrijavaNaslov.setText("Student nema prijavu za AG " + godina.getNaziv() + ".");
            btnDodajPrijavu.setVisible(true);
            prikaziFormuPrijave(false);
        } else {
            lblPrijavaNaslov.setText("Prijava za AG " + godina.getNaziv() + " · status: "
                    + prijava.getStatus().getOpis());
            btnDodajPrijavu.setVisible(false);
            popuniPrijavu(prijava);
            prikaziFormuPrijave(true);
        }
    }

    @FXML
    private void onDodajPrijavu() {
        Prijava nova = new Prijava();
        nova.setDatumPrijave(LocalDate.now());
        popuniPrijavu(nova);
        lblPrijavaNaslov.setText("Nova prijava za AG " + godina.getNaziv());
        btnDodajPrijavu.setVisible(false);
        prikaziFormuPrijave(true);
        cbFakultet.requestFocus();
    }

    @FXML
    private void onStaviNaListu() {
        if (prijava == null) {
            return;
        }
        if (prijava.getBodovi() == null && !AlertUtil.confirm(NASLOV, "Prijava nema upisane bodove, pa će na listi "
                + "čekanja biti iza svih koji ih imaju. Bodovi se mogu upisati i kasnije.\n\n"
                + "Staviti studenta na listu?")) {
            return;
        }
        try {
            prijavaService.staviNaListuCekanja(prijava.getId());
            ucitajPrijavu();
            poruka("Student je stavljen na listu čekanja.", "stu-uspjeh");
        } catch (PoslovnoPraviloException e) {
            AlertUtil.warn(NASLOV, e.getMessage());
            ucitajPrijavu();
        }
    }

    @FXML
    private void onOdbij() {
        if (prijava == null) {
            return;
        }
        Long prijavaId = prijava.getId();
        if (OdbijDijalogController.prikazi(btnOdbij.getScene().getWindow(), student.getPunoIme(),
                prijava.getStatus(), razlog -> prijavaService.odbij(prijavaId, razlog))) {
            ucitajPrijavu();
            poruka("Prijava je odbijena.", "stu-uspjeh");
        }
    }

    // --- smještaj (N-03 akcije na kartici studenta) ---

    /** Red tabele "Historija smještaja"; samo za prikaz. */
    record RedSmjestaja(String soba, LocalDate od, LocalDate doDatuma, String razlog, String napomena) {
    }

    private void ucitajSmjestaj() {
        aktivniSmjestaj = null;
        boolean ima = smjestajService != null && prijava != null;
        tabSmjestaj.setDisable(!ima);
        prikaziDugme(btnZaduzi, false);
        prikaziDugme(btnPremjesti, false);
        prikaziDugme(btnRazduzi, false);
        if (!ima) {
            tblSmjestaj.getItems().clear();
            return;
        }
        List<Smjestaj> historija = smjestajService.getHistorija(prijava.getId());
        tblSmjestaj.setItems(FXCollections.observableArrayList(historija.stream()
                .map(sm -> new RedSmjestaja(opisSobe(sm.getSobaId()), sm.getDatumZaduzenja(),
                        sm.getDatumRazduzenja(), sm.getRazlogRazduzenja() == null ? ""
                                : sm.getRazlogRazduzenja().getNaziv(), sm.getNapomena()))
                .toList()));
        aktivniSmjestaj = historija.stream().filter(Smjestaj::isAktivan).findFirst().orElse(null);

        StatusPrijave status = prijava.getStatus();
        if (aktivniSmjestaj != null) {
            lblSmjestajNaslov.setText("Soba " + opisSobe(aktivniSmjestaj.getSobaId()) + " · od "
                    + UnosFormat.datum(aktivniSmjestaj.getDatumZaduzenja()));
            lblSmjestajNapomena.setText("Premještaj zatvara staru sobu i otvara novu istog dana.");
            prikaziDugme(btnPremjesti, true);
            prikaziDugme(btnRazduzi, true);
            return;
        }
        lblSmjestajNaslov.setText("Student nema sobu u AG " + godina.getNaziv() + ".");
        switch (status) {
            case PRIJAVLJEN, PRIMLJEN -> {
                lblSmjestajNapomena.setText("Zaduženjem prijava prelazi u „primljen“.");
                prikaziDugme(btnZaduzi, true);
            }
            case LISTA_CEKANJA -> lblSmjestajNapomena.setText(
                    "Student je na listi čekanja. Soba se dodjeljuje preko „Primi“ na ekranu Lista čekanja.");
            case ODBIJEN -> lblSmjestajNapomena.setText("Prijava je odbijena, soba se ne može zadužiti.");
            case ISELJEN -> lblSmjestajNapomena.setText("Student je iseljen u ovoj akademskoj godini.");
        }
    }

    /** "20 · 2. sprat, ženska"; ako soba u međuvremenu nestane, samo id. */
    private String opisSobe(Long sobaId) {
        return sobaService.getSoba(sobaId)
                .map(so -> so.getBroj() + " · " + Soba.nazivSprata(so.getSprat()))
                .orElse("#" + sobaId);
    }

    @FXML
    private void onZaduzi() {
        if (prijava == null || godina == null) {
            return;
        }
        BigDecimal cijena;
        try {
            cijena = cijenaService.getCijena(godina.getId());
        } catch (PoslovnoPraviloException e) {
            cijena = null;
        }
        if (ZaduzenjeStudentaDijalogController.zaduzi(btnZaduzi.getScene().getWindow(), smjestajService,
                sobaService, prijava.getId(), student.getPunoIme(), student.getSpol(), prijava.getStatus(),
                prijava.getBrojKartice(), godina, cijena)) {
            ucitajPrijavu();
            poruka("Student je zadužen.", "stu-uspjeh");
        }
    }

    @FXML
    private void onPremjesti() {
        Soba trenutna = aktivniSmjestaj == null ? null : sobaService.getSoba(aktivniSmjestaj.getSobaId()).orElse(null);
        if (trenutna == null) {
            return;
        }
        if (PremjestajDijalogController.prikazi(btnPremjesti.getScene().getWindow(), smjestajService, sobaService,
                stanar(), trenutna)) {
            ucitajPrijavu();
            poruka("Student je premješten.", "stu-uspjeh");
        }
    }

    @FXML
    private void onRazduzi() {
        if (aktivniSmjestaj == null || uplataService == null) {
            return;
        }
        String broj = sobaService.getSoba(aktivniSmjestaj.getSobaId()).map(Soba::getBroj).orElse("?");
        if (RazduzenjeDijalogController.prikazi(btnRazduzi.getScene().getWindow(), smjestajService, uplataService,
                stanar(), broj)) {
            ucitajPrijavu();
            poruka("Student je razdužen.", "stu-uspjeh");
        }
    }

    /** Aktivni smještaj u obliku koji traže dijalozi premještaja i razduženja (pravljeni za ekran sobe). */
    private StanarSobe stanar() {
        return new StanarSobe(aktivniSmjestaj.getId(), prijava.getId(), student.getIme(), student.getPrezime(),
                student.getImeRoditelja(), aktivniSmjestaj.getDatumZaduzenja(), null, null, null);
    }

    private static void prikaziDugme(Button b, boolean vidljivo) {
        b.setVisible(vidljivo);
        b.setManaged(vidljivo);
    }

    private void prikaziFormuPrijave(boolean vidljiva) {
        formaPrijave.setVisible(vidljiva);
        formaPrijave.setManaged(vidljiva);
    }

    private void popuniPrijavu(Prijava p) {
        cbFakultet.getEditor().setText(p.getFakultet());
        cbFakultet.setValue(p.getFakultet());
        txtGodinaCiklus.setText(p.getGodinaStudijaCiklus());
        txtTrajanje.setText(p.getTrajanjeStudija() == null ? "" : p.getTrajanjeStudija().toString());
        txtGodinaUpisa.setText(p.getGodinaUpisa() == null ? "" : p.getGodinaUpisa().toString());
        postaviDatum(dpDatumPrijave, p.getDatumPrijave());
        txtUgovor.setText(p.getBrojUgovora());
        txtKartica.setText(p.getBrojKartice());
        txtBodovi.setText(p.getBodovi() == null ? "" : UnosFormat.iznos(p.getBodovi()));
        chkLjekarsko.setSelected(p.isLjekarskoUvjerenje());
        chkFakultetsko.setSelected(p.isFakultetskoUvjerenje());
        txtNapomenaPrijave.setText(p.getNapomena());
        ucitanaPoljaPrijave = poljaPrijave();
    }

    private List<String> poljaPrijave() {
        return Stream.of(cbFakultet.getEditor().getText(), txtGodinaCiklus.getText(), txtTrajanje.getText(),
                        txtGodinaUpisa.getText(), dpDatumPrijave.getEditor().getText(), txtUgovor.getText(),
                        txtKartica.getText(), txtBodovi.getText(), String.valueOf(chkLjekarsko.isSelected()),
                        String.valueOf(chkFakultetsko.isSelected()), txtNapomenaPrijave.getText())
                .map(t -> t == null ? "" : t)
                .toList();
    }

    private boolean imaNesnimljenuPrijavu() {
        return student.getId() != null && godina != null && formaPrijave.isVisible()
                && !poljaPrijave().equals(ucitanaPoljaPrijave);
    }

    @FXML
    private void onSnimiPrijavu() {
        snimiPrijavu();
    }

    /** true ako je prijava snimljena. */
    private boolean snimiPrijavu() {
        ocistiGreske();
        Prijava p = prijava != null ? prijava : new Prijava();
        Map<String, String> greske = new LinkedHashMap<>();
        // Editable ComboBox: upisani tekst je u editoru dok se ne potvrdi Enterom.
        p.setFakultet(cbFakultet.getEditor().getText());
        p.setGodinaStudijaCiklus(txtGodinaCiklus.getText());
        p.setTrajanjeStudija(cijeliBroj(txtTrajanje, "trajanjeStudija", "Trajanje studija", greske));
        p.setGodinaUpisa(cijeliBroj(txtGodinaUpisa, "godinaUpisa", "Godina upisa", greske));
        String datumTekst = dpDatumPrijave.getEditor().getText();
        LocalDate datum = UnosFormat.datumIz(dpDatumPrijave);
        if (datum == null && datumTekst != null && !datumTekst.isBlank()) {
            greske.put("datumPrijave", "Datum prijave nije ispravan (npr. 09.09.2026.).");
        }
        p.setDatumPrijave(datum);
        p.setBrojUgovora(txtUgovor.getText());
        p.setBrojKartice(txtKartica.getText());
        p.setBodovi(decimalniBroj(txtBodovi, greske));
        p.setLjekarskoUvjerenje(chkLjekarsko.isSelected());
        p.setFakultetskoUvjerenje(chkFakultetsko.isSelected());
        p.setNapomena(txtNapomenaPrijave.getText());
        if (!greske.isEmpty()) {
            prikaziGreske(greske);
            return false;
        }
        try {
            if (p.getId() == null) {
                p.setStudentId(student.getId());
                p.setAkademskaGodinaId(godina.getId());
                prijavaService.kreiraj(p);
            } else {
                prijavaService.izmijeni(p);
            }
            ucitajPrijavu();
            poruka("Prijava je snimljena.", "stu-uspjeh");
            return true;
        } catch (ValidacijaException e) {
            prikaziGreske(e.getGreske());
        } catch (PoslovnoPraviloException e) {
            AlertUtil.warn(NASLOV, e.getMessage());
        }
        return false;
    }

    private static Integer cijeliBroj(TextField polje, String kljuc, String naziv, Map<String, String> greske) {
        String t = polje.getText() == null ? "" : polje.getText().strip();
        if (t.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(t);
        } catch (NumberFormatException e) {
            greske.put(kljuc, naziv + " mora biti cijeli broj.");
            return null;
        }
    }

    private static BigDecimal decimalniBroj(TextField polje, Map<String, String> greske) {
        String t = polje.getText() == null ? "" : polje.getText().strip();
        if (t.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(t.contains(",") ? t.replace(".", "").replace(',', '.') : t);
        } catch (NumberFormatException e) {
            greske.put("bodovi", "Bodovi moraju biti broj (npr. 41,50).");
            return null;
        }
    }

    // --- poruke i greške ---

    private void prikaziGreske(Map<String, String> greske) {
        // ValidacijaException ne čuva redoslijed, pa poruke idu redom polja na formi.
        List<String> poruke = greske.entrySet().stream()
                .sorted(Comparator.comparingInt(e -> {
                    int i = REDOSLIJED_POLJA.indexOf(e.getKey());
                    return i < 0 ? Integer.MAX_VALUE : i;
                }))
                .map(Map.Entry::getValue)
                .toList();
        greske.keySet().forEach(k -> {
            Node n = poljaZaGreske.get(k);
            if (n != null && !n.getStyleClass().contains("stu-polje-greska")) {
                n.getStyleClass().add("stu-polje-greska");
            }
        });
        poruka(String.join("\n", poruke), "stu-greske");
    }

    private void ocistiGreske() {
        poljaZaGreske.values().forEach(n -> n.getStyleClass().remove("stu-polje-greska"));
        sakrijPoruku();
    }

    private void poruka(String tekst, String stil) {
        lblPoruka.getStyleClass().removeAll("stu-greske", "stu-uspjeh", "stu-upozorenje");
        lblPoruka.getStyleClass().add(stil);
        lblPoruka.setText(tekst);
        lblPoruka.setVisible(true);
        lblPoruka.setManaged(true);
    }

    private void sakrijPoruku() {
        lblPoruka.setVisible(false);
        lblPoruka.setManaged(false);
    }

    /** Upisan tekst koji nije datum (prazno polje je u redu). */
    private static boolean neispravanDatum(DatePicker dp) {
        String t = dp.getEditor().getText();
        return t != null && !t.isBlank() && UnosFormat.datumIz(dp) == null;
    }

    private static void postaviDatum(DatePicker dp, LocalDate d) {
        dp.setValue(d);
        dp.getEditor().setText(UnosFormat.datum(d));
    }

    private static ReadOnlyStringWrapper tekst(String s) {
        return new ReadOnlyStringWrapper(s == null ? "" : s);
    }
}
