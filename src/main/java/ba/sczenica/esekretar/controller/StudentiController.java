package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.dao.StudentFilter;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Kanton;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StanjeSmjestaja;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StudentPregledRed;
import ba.sczenica.esekretar.service.AkademskaGodinaService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.StudentService;
import ba.sczenica.esekretar.ui.AlertUtil;
import java.math.BigDecimal;
import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lista studenata za aktivnu AG (D05-01, FR-05, FR-14). Lista se učita jednom u pozadini (NFR-04),
 * a pretraga i filteri rade nad učitanim redovima bez novog upita u bazu.
 */
public class StudentiController {

    private static final Logger log = LoggerFactory.getLogger(StudentiController.class);
    private static final String NASLOV = "Studenti";

    private final StudentService studentService;
    private final AkademskaGodinaService godinaService;

    private Consumer<Long> onOtvori = id -> { };
    private List<StudentPregledRed> sviRedovi = List.of();
    private AkademskaGodina godina;

    @FXML
    private Label lblGodina;
    @FXML
    private TextField txtPretraga;
    @FXML
    private ComboBox<Opcija<PrikazPrijava>> cbPrikaz;
    @FXML
    private ComboBox<Opcija<StanjeSmjestaja>> cbSmjestaj;
    @FXML
    private ComboBox<Opcija<String>> cbFakultet;
    @FXML
    private ComboBox<Opcija<Long>> cbKanton;
    @FXML
    private ComboBox<Opcija<String>> cbOpcina;
    @FXML
    private ComboBox<Opcija<String>> cbGodina;
    @FXML
    private ComboBox<Opcija<Spol>> cbSpol;
    @FXML
    private CheckBox chkStrani;
    @FXML
    private CheckBox chkBezFoto;
    @FXML
    private CheckBox chkUvjerenja;
    @FXML
    private TableView<StudentPregledRed> tabela;
    @FXML
    private Label lblBroj;
    @FXML
    private Label lblPrazno;

    /** Šta lista prikazuje u odnosu na prijave u AG. */
    private record PrikazPrijava(Boolean saPrijavom, StatusPrijave status) {
    }

    public StudentiController(AppContext appContext) {
        this(appContext.studentService(), appContext.akademskaGodinaService());
    }

    public StudentiController(StudentService studentService, AkademskaGodinaService godinaService) {
        this.studentService = Objects.requireNonNull(studentService);
        this.godinaService = Objects.requireNonNull(godinaService);
    }

    /** Otvaranje kartice studenta; null = novi student. */
    public void setOnOtvori(Consumer<Long> onOtvori) {
        this.onOtvori = Objects.requireNonNull(onOtvori);
    }

    /** Filteri koje otvara obavijest s dashboarda (M-05). */
    public enum BrziFilter {
        /** Strani studenti s prijavom u AG (istek boravka). */
        STRANI,
        /** Primljeni bez fotografije. */
        BEZ_FOTOGRAFIJE,
        /** Primljeni kojima fali uvjerenje. */
        NEDOSTAJU_UVJERENJA
    }

    /** Postavi filtere tako da lista pokaže iste studente kao obavijest (pravila u NotifikacijaPravilaStudenata). */
    public void primijeniBrziFilter(BrziFilter filter) {
        onOcisti();
        switch (Objects.requireNonNull(filter)) {
            case STRANI -> chkStrani.setSelected(true);
            case BEZ_FOTOGRAFIJE -> {
                izaberiStatus(StatusPrijave.PRIMLJEN);
                chkBezFoto.setSelected(true);
            }
            case NEDOSTAJU_UVJERENJA -> {
                izaberiStatus(StatusPrijave.PRIMLJEN);
                chkUvjerenja.setSelected(true);
            }
        }
    }

    private void izaberiStatus(StatusPrijave status) {
        cbPrikaz.getItems().stream()
                .filter(o -> o.vrijednost() != null && o.vrijednost().status() == status)
                .findFirst()
                .ifPresent(cbPrikaz::setValue);
    }

    @FXML
    private void initialize() {
        napraviKolone();
        napuniFiltere();
        tabela.setRowFactory(t -> {
            TableRow<StudentPregledRed> red = new TableRow<>();
            red.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !red.isEmpty()) {
                    onOtvori.accept(red.getItem().studentId());
                }
            });
            return red;
        });
        tabela.setOnKeyPressed(e -> {
            StudentPregledRed red = tabela.getSelectionModel().getSelectedItem();
            if (e.getCode() == KeyCode.ENTER && red != null) {
                onOtvori.accept(red.studentId());
            }
        });
        txtPretraga.textProperty().addListener((o, s, n) -> primijeniFilter());
        for (ComboBox<?> cb : List.of(cbPrikaz, cbSmjestaj, cbFakultet, cbGodina, cbKanton, cbOpcina, cbSpol)) {
            cb.valueProperty().addListener((o, s, n) -> primijeniFilter());
        }
        for (CheckBox chk : List.of(chkStrani, chkBezFoto, chkUvjerenja)) {
            chk.selectedProperty().addListener((o, s, n) -> primijeniFilter());
        }
        ucitaj();
    }

    @FXML
    private void onNovi() {
        onOtvori.accept(null);
    }

    @FXML
    private void onOsvjezi() {
        ucitaj();
    }

    @FXML
    private void onOcisti() {
        txtPretraga.clear();
        cbPrikaz.getSelectionModel().selectFirst();
        for (ComboBox<?> cb : List.of(cbSmjestaj, cbFakultet, cbGodina, cbKanton, cbOpcina, cbSpol)) {
            cb.getSelectionModel().selectFirst();
        }
        chkStrani.setSelected(false);
        chkBezFoto.setSelected(false);
        chkUvjerenja.setSelected(false);
    }

    private void ucitaj() {
        try {
            godina = godinaService.getAktivna();
        } catch (PoslovnoPraviloException e) {
            lblGodina.setText("");
            lblPrazno.setText(e.getMessage() + " Postavi je na ekranu Akademske godine.");
            tabela.getItems().clear();
            return;
        }
        lblGodina.setText("AG " + godina.getNaziv());
        lblPrazno.setText("Učitavanje…");
        Long godinaId = godina.getId();
        Task<List<StudentPregledRed>> task = new Task<>() {
            @Override
            protected List<StudentPregledRed> call() {
                return studentService.getPregled(godinaId);
            }
        };
        task.setOnSucceeded(e -> {
            sviRedovi = task.getValue();
            lblPrazno.setText("Nema studenata za izabrane filtere.");
            dopuniFiltere();
            primijeniFilter();
        });
        task.setOnFailed(e -> {
            log.error("Lista studenata nije učitana", task.getException());
            lblPrazno.setText("Lista nije učitana.");
            AlertUtil.error(NASLOV, "Lista studenata se ne može učitati: " + task.getException().getMessage());
        });
        Thread nit = new Thread(task, "studenti-lista");
        nit.setDaemon(true);
        nit.start();
    }

    private void primijeniFilter() {
        StudentFilter f = new StudentFilter();
        f.setTekst(txtPretraga.getText());
        PrikazPrijava prikaz = vrijednost(cbPrikaz);
        if (prikaz != null) {
            f.setSaPrijavom(prikaz.saPrijavom());
            f.setStatus(prikaz.status());
        }
        f.setStanjeSmjestaja(vrijednost(cbSmjestaj));
        f.setFakultet(vrijednost(cbFakultet));
        f.setGodinaStudija(vrijednost(cbGodina));
        f.setKantonId(vrijednost(cbKanton));
        f.setOpcina(vrijednost(cbOpcina));
        f.setSpol(vrijednost(cbSpol));
        f.setStrani(chkStrani.isSelected() ? Boolean.TRUE : null);
        f.setBezFotografije(chkBezFoto.isSelected());
        f.setNedostajuUvjerenja(chkUvjerenja.isSelected());

        List<StudentPregledRed> prikazani = StudentService.filtriraj(sviRedovi, f);
        tabela.setItems(FXCollections.observableArrayList(prikazani));
        lblBroj.setText("Prikazano " + prikazani.size() + " od " + sviRedovi.size() + " studenata");
    }

    private static <T> T vrijednost(ComboBox<Opcija<T>> cb) {
        Opcija<T> o = cb.getValue();
        return o == null ? null : o.vrijednost();
    }

    // --- filteri ---

    private void napuniFiltere() {
        List<Opcija<PrikazPrijava>> prikazi = new ArrayList<>();
        prikazi.add(new Opcija<>("Sve prijave AG", new PrikazPrijava(true, null)));
        for (StatusPrijave s : StatusPrijave.values()) {
            prikazi.add(new Opcija<>("Status: " + s.getOpis(), new PrikazPrijava(true, s)));
        }
        prikazi.add(new Opcija<>("Bez prijave u AG", new PrikazPrijava(false, null)));
        prikazi.add(new Opcija<>("Svi studenti", new PrikazPrijava(null, null)));
        postavi(cbPrikaz, prikazi);

        List<Opcija<StanjeSmjestaja>> smjestaj = new ArrayList<>();
        smjestaj.add(new Opcija<>("Smještaj: svi", null));
        for (StanjeSmjestaja s : StanjeSmjestaja.values()) {
            smjestaj.add(new Opcija<>(s.toString().substring(0, 1).toUpperCase() + s.toString().substring(1), s));
        }
        postavi(cbSmjestaj, smjestaj);

        List<Opcija<Spol>> spol = new ArrayList<>();
        spol.add(new Opcija<>("Spol: svi", null));
        spol.add(new Opcija<>("M", Spol.M));
        spol.add(new Opcija<>("Ž", Spol.Z));
        postavi(cbSpol, spol);

        List<Opcija<Long>> kantoni = new ArrayList<>();
        kantoni.add(new Opcija<>("Kanton: svi", null));
        for (Kanton k : studentService.getKantoni()) {
            kantoni.add(new Opcija<>(k.getSifra(), k.getId()));
        }
        postavi(cbKanton, kantoni);

        postavi(cbFakultet, List.of(new Opcija<>("Fakultet: svi", null)));
        postavi(cbGodina, List.of(new Opcija<>("Godina: sve", null)));
        postavi(cbOpcina, List.of(new Opcija<>("Općina: sve", null)));
    }

    /** Fakulteti, godine studija i općine u filteru: prijedlozi plus ono što stvarno postoji u podacima (i slobodan unos). */
    private void dopuniFiltere() {
        Collator bs = Collator.getInstance(Locale.forLanguageTag("bs"));
        TreeSet<String> fakulteti = new TreeSet<>(bs);
        fakulteti.addAll(studentService.getFakultetiPrijedlozi());
        TreeSet<String> opcine = new TreeSet<>(bs);
        TreeSet<String> godine = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (StudentPregledRed r : sviRedovi) {
            if (r.fakultet() != null) {
                fakulteti.add(r.fakultet());
            }
            if (r.opcina() != null) {
                opcine.add(r.opcina());
            }
            if (r.godinaStudijaCiklus() != null && !r.godinaStudijaCiklus().isBlank()) {
                godine.add(r.godinaStudijaCiklus().strip());
            }
        }
        zamijeni(cbFakultet, "Fakultet: svi", fakulteti);
        zamijeni(cbGodina, "Godina: sve", godine);
        zamijeni(cbOpcina, "Općina: sve", opcine);
    }

    private static void zamijeni(ComboBox<Opcija<String>> cb, String sve, TreeSet<String> vrijednosti) {
        String izabrano = vrijednost(cb);
        List<Opcija<String>> opcije = new ArrayList<>();
        opcije.add(new Opcija<>(sve, null));
        vrijednosti.forEach(v -> opcije.add(new Opcija<>(v, v)));
        cb.setItems(FXCollections.observableArrayList(opcije));
        cb.getSelectionModel().select(opcije.stream()
                .filter(o -> Objects.equals(o.vrijednost(), izabrano)).findFirst().orElse(opcije.getFirst()));
    }

    private static <T> void postavi(ComboBox<Opcija<T>> cb, List<Opcija<T>> opcije) {
        cb.setItems(FXCollections.observableArrayList(opcije));
        cb.getSelectionModel().selectFirst();
    }

    // --- kolone (redoslijed kao Excel sekretarice, SRS §8.2) ---

    private void napraviKolone() {
        TableColumn<StudentPregledRed, StudentPregledRed> rbr = new TableColumn<>("R.br.");
        rbr.setPrefWidth(50);
        rbr.setSortable(false);
        // Bez vrijednosti se ćelija ne osvježi kad se red ponovo popuni, pa broj nestane poslije filtera.
        rbr.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        rbr.getStyleClass().add("stu-broj");
        rbr.setCellFactory(k -> new TableCell<>() {
            @Override
            protected void updateItem(StudentPregledRed item, boolean prazan) {
                super.updateItem(item, prazan);
                setText(prazan || item == null ? null : String.valueOf(getIndex() + 1));
            }
        });

        TableColumn<StudentPregledRed, StatusPrijave> status = new TableColumn<>("Status");
        status.setPrefWidth(110);
        status.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().status()));
        status.setCellFactory(k -> new TableCell<>() {
            private final Label bedz = new Label();

            @Override
            protected void updateItem(StatusPrijave s, boolean prazan) {
                super.updateItem(s, prazan);
                if (prazan || s == null) {
                    setGraphic(null);
                    setText(prazan ? null : "bez prijave");
                    getStyleClass().remove("stu-prigusen");
                    if (!prazan) {
                        getStyleClass().add("stu-prigusen");
                    }
                } else {
                    getStyleClass().remove("stu-prigusen");
                    setText(null);
                    StudentPrikaz.bedz(bedz, s);
                    setGraphic(bedz);
                }
            }
        });

        TableColumn<StudentPregledRed, BigDecimal> dug = new TableColumn<>("Dug (KM)");
        dug.setPrefWidth(80);
        dug.getStyleClass().add("stu-broj");
        dug.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().dug()));
        dug.setCellFactory(k -> new TableCell<>() {
            @Override
            protected void updateItem(BigDecimal d, boolean prazan) {
                super.updateItem(d, prazan);
                getStyleClass().remove("stu-dug");
                setText(prazan || d == null ? null : UnosFormat.iznos(d));
                if (!prazan && d != null && d.signum() > 0) {
                    getStyleClass().add("stu-dug");
                }
            }
        });

        TableColumn<StudentPregledRed, String> ime = tekst("Prezime (ime roditelja) Ime", 220,
                StudentPregledRed::punoIme);
        ime.setStyle("-fx-font-weight: bold;");

        tabela.getColumns().setAll(List.of(
                rbr,
                ime,
                status,
                tekst("Tel. roditelja", 160, StudentPregledRed::telefoniRoditelja),
                tekst("Kanton", 75, StudentPregledRed::kantonSifra),
                tekst("Općina", 100, StudentPregledRed::opcina),
                tekst("Adresa", 170, StudentPregledRed::adresa),
                sredina(tekst("Spol", 45, r -> r.spol().getOznaka())),
                tekst("E-mail", 180, StudentPregledRed::email),
                tekst("Telefon", 100, StudentPregledRed::telefon),
                tekst("JMBG / pasoš", 115, r -> r.jmbg() != null ? r.jmbg() : r.brojPasosa()),
                tekst("Lična", 90, StudentPregledRed::brojLicne),
                tekst("Ugovor", 130, StudentPregledRed::brojUgovora),
                tekst("Fakultet", 200, StudentPregledRed::fakultet),
                sredina(tekst("God.", 50, StudentPregledRed::godinaStudijaCiklus)),
                sredina(tekst("Traj.", 50, r -> broj(r.trajanjeStudija()))),
                sredina(tekst("Upis", 55, r -> broj(r.godinaUpisa()))),
                tekst("Datum prijave", 100, r -> UnosFormat.datum(r.datumPrijave())),
                sredina(tekst("Soba", 50, StudentPregledRed::soba)),
                tekst("Zaduženje", 90, r -> UnosFormat.datum(r.datumZaduzenja())),
                sredina(tekst("Kartica", 65, StudentPregledRed::brojKartice)),
                sredina(tekst("Ljek.", 45, r -> r.imaPrijavu() ? StudentPrikaz.da(r.ljekarskoUvjerenje()) : null)),
                sredina(tekst("Fak.", 45, r -> r.imaPrijavu() ? StudentPrikaz.da(r.fakultetskoUvjerenje()) : null)),
                sredina(tekst("Foto", 50, r -> r.imaFotografiju() ? "✓" : "nema")),
                dug,
                // Nije Excel kolona (FR-11), pa ide iza njih; puna je samo kod stranih studenata.
                tekst("Država", 90, StudentPregledRed::drzava)));
    }

    private static TableColumn<StudentPregledRed, String> tekst(String naslov, double sirina,
                                                                 Function<StudentPregledRed, String> vrijednost) {
        TableColumn<StudentPregledRed, String> k = new TableColumn<>(naslov);
        k.setPrefWidth(sirina);
        k.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(vrijednost.apply(c.getValue())));
        return k;
    }

    private static TableColumn<StudentPregledRed, String> sredina(TableColumn<StudentPregledRed, String> k) {
        k.getStyleClass().add("stu-sredina");
        return k;
    }

    private static String broj(Integer i) {
        return i == null ? null : i.toString();
    }
}
