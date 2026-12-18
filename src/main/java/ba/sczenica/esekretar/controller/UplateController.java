package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.MjesecUplate;
import ba.sczenica.esekretar.model.Mjeseci;
import ba.sczenica.esekretar.model.SazetakDugovanja;
import ba.sczenica.esekretar.model.StanjeMjeseca;
import ba.sczenica.esekretar.report.FormatIzvoza;
import ba.sczenica.esekretar.service.AkademskaGodinaService;
import ba.sczenica.esekretar.service.IzvjestajService;
import ba.sczenica.esekretar.service.ObracunUplata;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.UplataService;
import ba.sczenica.esekretar.ui.AlertUtil;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Ekran "Uplate": matrica (mockup D06-05) i dugovanja (D06-07), FR-12.
 * Dvoklik na ćeliju matrice otvara unos/izmjenu uplate za taj mjesec (D06-06).
 */
public class UplateController {

    /** Red tabele: student ili zbirni red "Ukupno". */
    private record RedMatrice(int rbr, KarticaUplata kartica, Map<Integer, BigDecimal> zbir, BigDecimal dug,
                              String ukupnoTekst) {
        boolean ukupno() {
            return kartica == null;
        }
    }

    private final UplataService uplataService;
    private final AkademskaGodinaService godinaService;
    private final IzvjestajService izvjestajService;
    private AkademskaGodina godina;
    private List<KarticaUplata> sviRedovi = List.of();
    private List<KarticaUplata> prikazani = List.of();
    /** Dužnici s ekrana dugovanja (za izvoz); tabela još pokazuje i preplate za povrat. */
    private List<KarticaUplata> duznici = List.of();
    private String greska;

    @FXML private ComboBox<AkademskaGodina> godinaPolje;
    @FXML private TabPane tabovi;
    @FXML private Tab matricaTab;
    @FXML private Tab dugovanjaTab;
    @FXML private ToggleGroup pregledGrupa;
    @FXML private ToggleButton aktivniBtn;
    @FXML private ToggleButton razduzeniBtn;
    @FXML private CheckBox samoDuznici;
    @FXML private Button matricaPdf;
    @FXML private Button matricaExcel;
    @FXML private TableView<RedMatrice> matrica;
    @FXML private DatePicker stanjeNaPolje;
    @FXML private CheckBox samoAktivni;
    @FXML private Button dugPdf;
    @FXML private Button dugExcel;
    @FXML private Label duznikaLabel;
    @FXML private Label ukupanDugLabel;
    @FXML private Label naplacenoNaslov;
    @FXML private Label naplacenoLabel;
    @FXML private TableView<KarticaUplata> dugovanja;

    public UplateController(AppContext appContext) {
        this(appContext.uplataService(), appContext.akademskaGodinaService(), appContext.izvjestajService());
    }

    public UplateController(UplataService uplataService, AkademskaGodinaService godinaService,
                            IzvjestajService izvjestajService) {
        this.uplataService = uplataService;
        this.godinaService = godinaService;
        this.izvjestajService = izvjestajService;
    }

    @FXML
    private void initialize() {
        matricaPdf.setOnAction(e -> izveziMatricu(FormatIzvoza.PDF));
        matricaExcel.setOnAction(e -> izveziMatricu(FormatIzvoza.XLSX));
        dugPdf.setOnAction(e -> izveziDugovanja(FormatIzvoza.PDF));
        dugExcel.setOnAction(e -> izveziDugovanja(FormatIzvoza.XLSX));
        pregledGrupa.selectedToggleProperty().addListener((o, a, b) -> {
            if (b == null) {
                a.setSelected(true);
            } else {
                prikaziMatricu();
            }
        });
        samoDuznici.selectedProperty().addListener((o, a, b) -> prikaziMatricu());
        CelijaPunogTeksta.pripremi(matrica);
        UnosFormat.postaviDatum(stanjeNaPolje);
        stanjeNaPolje.setValue(uplataService.danas());
        stanjeNaPolje.valueProperty().addListener((o, a, b) -> osvjeziDugovanja());
        samoAktivni.selectedProperty().addListener((o, a, b) -> osvjeziDugovanja());
        pripremiDugovanja();

        godinaPolje.setConverter(new StringConverter<>() {
            @Override
            public String toString(AkademskaGodina g) {
                return g == null ? "" : g.getNaziv() + (g.isAktivna() ? " (aktivna)" : "");
            }

            @Override
            public AkademskaGodina fromString(String s) {
                return null;
            }
        });
        List<AkademskaGodina> godine = godinaService.getSve();
        godinaPolje.getItems().setAll(godine);
        godine.stream().filter(AkademskaGodina::isAktivna).findFirst()
                .or(() -> godine.stream().findFirst())
                .ifPresent(godinaPolje::setValue);
        godinaPolje.valueProperty().addListener((o, a, b) -> osvjezi());
        osvjezi();
    }

    /** Otvara pregled dugovanja (npr. iz obavijesti). */
    public void prikaziDugovanja() {
        tabovi.getSelectionModel().select(dugovanjaTab);
    }

    /** Ponovo učitava matricu i dugovanja. */
    public void osvjezi() {
        godina = godinaPolje.getValue();
        if (godina == null) {
            matrica.getColumns().clear();
            matrica.getItems().clear();
            matrica.setPlaceholder(new Label("Nema akademske godine. Kreirajte je na ekranu „Akad. godine / cijena“."));
            return;
        }
        greska = null;
        try {
            sviRedovi = uplataService.getMatrica(godina.getId());
        } catch (PoslovnoPraviloException e) {
            sviRedovi = List.of();
            greska = e.getMessage();
        }
        napraviKoloneMatrice();
        prikaziMatricu();
        osvjeziDugovanja();
    }

    // --- matrica ---

    private void napraviKoloneMatrice() {
        TableColumn<RedMatrice, String> rbr = kolona("R.BR.", 54,
                r -> r.ukupno() ? "" : Integer.toString(r.rbr()));
        TableColumn<RedMatrice, String> ime = kolona("PREZIME (IME RODITELJA) IME", 230,
                r -> r.ukupno() ? r.ukupnoTekst() : r.kartica().punoIme());
        ime.getStyleClass().add("kolona-tekst");
        TableColumn<RedMatrice, String> soba = kolona("SOBA", 56, r -> r.ukupno() ? "" : r.kartica().soba());
        List<TableColumn<RedMatrice, ?>> kolone = new ArrayList<>();
        kolone.add(rbr);
        kolone.add(ime);
        kolone.add(soba);
        for (YearMonth m : ObracunUplata.mjeseci(godina)) {
            kolone.add(mjesecKolona(m.getMonthValue()));
        }
        TableColumn<RedMatrice, BigDecimal> dug = new TableColumn<>("DUG");
        dug.setPrefWidth(88);
        dug.setSortable(false);
        dug.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().dug()));
        CelijaPunogTeksta.tekstZaSirinu(dug, r -> r.dug() == null ? null : UnosFormat.iznos(r.dug()));
        dug.setCellFactory(k -> new CelijaPunogTeksta<>() {
            @Override
            protected void updateItem(BigDecimal d, boolean prazno) {
                super.updateItem(d, prazno);
                getStyleClass().removeAll("celija-dug", "celija-ok", "celija-povrat");
                setTooltip(null);
                if (prazno || d == null) {
                    setText(null);
                    return;
                }
                setText(UnosFormat.iznos(d));
                RedMatrice r = getTableRow() == null ? null : getTableRow().getItem();
                if (r != null && !r.ukupno() && r.kartica().imaZaPovrat()) {
                    getStyleClass().add("celija-povrat");
                    setTooltip(new Tooltip(tekstPovrata(r.kartica())));
                } else {
                    getStyleClass().add(d.signum() > 0 ? "celija-dug" : "celija-ok");
                }
            }
        });
        kolone.add(dug);
        // Sve kolone odjednom: dok je tabela prikazana, svako pojedinačno dodavanje pokrene
        // CONSTRAINED politiku, pa prva kolona uzme cijelu širinu, a ostale se skupe (bug 16).
        matrica.getColumns().setAll(kolone);
        matrica.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        matrica.setRowFactory(t -> new TableRow<>() {
            @Override
            protected void updateItem(RedMatrice r, boolean prazno) {
                super.updateItem(r, prazno);
                getStyleClass().remove("red-ukupno");
                if (!prazno && r != null && r.ukupno()) {
                    getStyleClass().add("red-ukupno");
                }
            }
        });
    }

    private TableColumn<RedMatrice, RedMatrice> mjesecKolona(int mjesec) {
        TableColumn<RedMatrice, RedMatrice> k = new TableColumn<>(Mjeseci.rimski(mjesec));
        k.setPrefWidth(62);
        k.setSortable(false);
        k.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        CelijaPunogTeksta.tekstZaSirinu(k, r -> tekstZaSirinu(r, mjesec));
        k.setCellFactory(kol -> {
            TableCell<RedMatrice, RedMatrice> celija = new CelijaPunogTeksta<>() {
                @Override
                protected void updateItem(RedMatrice r, boolean prazno) {
                    super.updateItem(r, prazno);
                    getStyleClass().removeAll("celija-prije", "celija-neplaceno", "celija-povrat");
                    setTooltip(null);
                    if (prazno || r == null) {
                        setText(null);
                        return;
                    }
                    if (r.ukupno()) {
                        BigDecimal z = r.zbir().get(mjesec);
                        setText(z == null ? null : UnosFormat.iznos(z));
                        return;
                    }
                    MjesecUplate mu = r.kartica().mjesec(mjesec);
                    if (mu == null) {
                        setText(null);
                        return;
                    }
                    switch (mu.stanje()) {
                        case PLACENO -> setText(UnosFormat.iznos(mu.uplaceno()));
                        case ZA_POVRAT -> {
                            setText(UnosFormat.iznos(mu.uplaceno()));
                            getStyleClass().add("celija-povrat");
                            setTooltip(new Tooltip("Uplata za mjesec poslije razduženja: novac treba vratiti studentu."));
                        }
                        case NEPLACENO -> {
                            setText("0,00");
                            getStyleClass().add("celija-neplaceno");
                        }
                        case PRIJE_ZADUZENJA -> {
                            setText("—");
                            getStyleClass().add("celija-prije");
                        }
                        default -> setText(null);
                    }
                }
            };
            celija.setOnMouseClicked(e -> {
                RedMatrice r = celija.getItem();
                if (e.getClickCount() == 2 && r != null && !r.ukupno()) {
                    otvoriUnos(r.kartica().prijavaId(), mjesec);
                }
            });
            return celija;
        });
        return k;
    }

    /** Najduži tekst koji ćelija mjeseca može prikazati u tom redu (zbir, uplata ili "0,00"). */
    private static String tekstZaSirinu(RedMatrice r, int mjesec) {
        BigDecimal iznos = r.ukupno() ? r.zbir().get(mjesec)
                : r.kartica().mjesec(mjesec) == null ? null : r.kartica().mjesec(mjesec).uplaceno();
        return iznos == null ? null : UnosFormat.iznos(iznos);
    }

    private void prikaziMatricu() {
        long aktivnih = sviRedovi.stream().filter(KarticaUplata::aktivan).count();
        aktivniBtn.setText("Aktivni (" + aktivnih + ")");
        razduzeniBtn.setText("Razduženi (" + (sviRedovi.size() - aktivnih) + ")");
        boolean aktivni = pregledGrupa.getSelectedToggle() != razduzeniBtn;
        List<KarticaUplata> uGrupi = sviRedovi.stream().filter(k -> k.aktivan() == aktivni).toList();
        prikazani = uGrupi.stream()
                .filter(k -> !samoDuznici.isSelected() || k.isDuznik())
                .toList();

        List<RedMatrice> redovi = new ArrayList<>();
        Map<Integer, BigDecimal> zbir = new LinkedHashMap<>();
        BigDecimal zbirDug = BigDecimal.ZERO;
        int rbr = 1;
        for (KarticaUplata k : prikazani) {
            redovi.add(new RedMatrice(rbr++, k, Map.of(), k.dug(), null));
            for (MjesecUplate mu : k.mjeseci()) {
                if (mu.uplata() != null) {
                    zbir.merge(mu.broj(), mu.uplaceno(), BigDecimal::add);
                }
            }
            zbirDug = zbirDug.add(k.dug());
        }
        if (!prikazani.isEmpty()) {
            redovi.add(new RedMatrice(0, null, zbir, zbirDug,
                    "Ukupno (" + prikazani.size() + " od " + uGrupi.size() + ")"));
        }
        if (greska != null) {
            matrica.setPlaceholder(new Label(greska));
        } else if (sviRedovi.isEmpty() && godina != null) {
            matrica.setPlaceholder(new Label("U AG " + godina.getNaziv() + " još niko nije zadužen u sobu."));
        } else {
            matrica.setPlaceholder(new Label("Nema studenata za odabrani pregled."));
        }
        matrica.getItems().setAll(redovi);
    }

    @FXML
    private void unosUplate() {
        RedMatrice izabran = matrica.getSelectionModel().getSelectedItem();
        otvoriUnos(izabran == null || izabran.ukupno() ? null : izabran.kartica().prijavaId(), null);
    }

    private void otvoriUnos(Long prijavaId, Integer mjesec) {
        if (godina == null) {
            return;
        }
        if (UnosUplateDijalogController.prikazi(matrica.getScene().getWindow(), uplataService, godina,
                sviRedovi, prijavaId, mjesec)) {
            osvjezi();
        }
    }

    // --- izvoz (N-05): ono što je na ekranu ---

    private void izveziMatricu(FormatIzvoza format) {
        if (godina == null) {
            return;
        }
        String opis = (pregledGrupa.getSelectedToggle() == razduzeniBtn ? "razduženi" : "aktivni")
                + (samoDuznici.isSelected() ? ", samo dužnici" : "");
        IzvozFajla.izvezi(matrica.getScene().getWindow(), izvjestajService, format,
                () -> izvjestajService.matricaUplata(godina.getId(), prikazani, opis),
                List.of(matricaPdf, matricaExcel));
    }

    private void izveziDugovanja(FormatIzvoza format) {
        if (godina == null) {
            return;
        }
        LocalDate stanjeNa = UnosFormat.datumIz(stanjeNaPolje);
        List<KarticaUplata> zaIzvoz = duznici;
        IzvozFajla.izvezi(dugovanja.getScene().getWindow(), izvjestajService, format,
                () -> izvjestajService.dugovanja(godina.getId(), zaIzvoz, stanjeNa), List.of(dugPdf, dugExcel));
    }

    // --- dugovanja ---

    private void pripremiDugovanja() {
        TableColumn<KarticaUplata, String> student = new TableColumn<>("STUDENT");
        student.setPrefWidth(240);
        student.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().punoIme()
                + (c.getValue().aktivan() ? "" : " (razdužen)")));
        TableColumn<KarticaUplata, String> soba = new TableColumn<>("SOBA");
        soba.setPrefWidth(60);
        soba.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().soba()));
        TableColumn<KarticaUplata, String> neplaceno = new TableColumn<>("NEPLAĆENO");
        neplaceno.setPrefWidth(140);
        neplaceno.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(Mjeseci.lista(c.getValue().neplaceniMjeseci())));
        TableColumn<KarticaUplata, String> dug = new TableColumn<>("DUG (KM)");
        dug.setPrefWidth(100);
        dug.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(UnosFormat.iznos(c.getValue().dug())));
        dug.setCellFactory(k -> new TableCell<>() {
            @Override
            protected void updateItem(String s, boolean prazno) {
                super.updateItem(s, prazno);
                setText(prazno ? null : s);
                setStyle("-fx-alignment: center-right;");
                getStyleClass().removeAll("celija-dug", "celija-povrat");
                setTooltip(null);
                KarticaUplata k = prazno || getTableRow() == null ? null : getTableRow().getItem();
                if (k != null && !k.isDuznik()) {
                    getStyleClass().add("celija-povrat");
                    setTooltip(new Tooltip(tekstPovrata(k)));
                } else if (!prazno) {
                    getStyleClass().add("celija-dug");
                }
            }
        });
        TableColumn<KarticaUplata, KarticaUplata> status = new TableColumn<>("STATUS");
        status.setPrefWidth(110);
        status.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        status.setCellFactory(k -> new TableCell<>() {
            @Override
            protected void updateItem(KarticaUplata kartica, boolean prazno) {
                super.updateItem(kartica, prazno);
                if (prazno || kartica == null) {
                    setGraphic(null);
                    return;
                }
                HBox bedzevi = new HBox(4);
                if (kartica.isDuznik()) {
                    int n = kartica.neplaceniMjeseci().size();
                    Label bedz = new Label(n >= 2 ? "2+ mjeseca" : n == 1 ? "1 mjesec" : "djelimično");
                    bedz.getStyleClass().addAll("bedz", n >= 2 ? "bedz-dug2" : "bedz-dug1");
                    bedzevi.getChildren().add(bedz);
                }
                if (kartica.imaZaPovrat()) {
                    Label bedz = new Label("povrat " + Mjeseci.lista(kartica.mjeseciZaPovrat()));
                    bedz.getStyleClass().addAll("bedz", "bedz-povrat");
                    bedz.setTooltip(new Tooltip(tekstPovrata(kartica)));
                    bedzevi.getChildren().add(bedz);
                }
                setGraphic(bedzevi);
            }
        });
        TableColumn<KarticaUplata, KarticaUplata> akcije = new TableColumn<>("");
        akcije.setPrefWidth(230);
        akcije.setMinWidth(230);
        akcije.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        akcije.setCellFactory(k -> new TableCell<>() {
            private final Button kartica = new Button("Kartica");
            private final Button unesi = new Button("Unesi uplatu");
            private final HBox box = new HBox(6, kartica, unesi);

            {
                kartica.setMinWidth(Region.USE_PREF_SIZE);
                unesi.setMinWidth(Region.USE_PREF_SIZE);
                unesi.getStyleClass().add("dugme-glavno");
                kartica.setOnAction(e -> prikaziKarticu(getItem()));
                unesi.setOnAction(e -> otvoriUnos(getItem().prijavaId(), null));
            }

            @Override
            protected void updateItem(KarticaUplata red, boolean prazno) {
                super.updateItem(red, prazno);
                setGraphic(prazno || red == null ? null : box);
            }
        });
        dugovanja.getColumns().add(student);
        dugovanja.getColumns().add(soba);
        dugovanja.getColumns().add(neplaceno);
        dugovanja.getColumns().add(dug);
        dugovanja.getColumns().add(status);
        dugovanja.getColumns().add(akcije);
        dugovanja.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        dugovanja.setPlaceholder(new Label("Nema dužnika ni preplata za povrat."));
    }

    private void osvjeziDugovanja() {
        if (godina == null) {
            return;
        }
        LocalDate stanjeNa = UnosFormat.datumIz(stanjeNaPolje);
        if (stanjeNa == null) {
            stanjeNa = uplataService.danas();
        }
        try {
            duznici = uplataService.getDugovanja(godina.getId(), stanjeNa, samoAktivni.isSelected());
            SazetakDugovanja s = uplataService.getSazetak(godina.getId(), duznici, stanjeNa);
            // Preplate za povrat su uvijek razduženi, pa se vide i kad je uključeno "samo aktivni" (bug 10).
            List<KarticaUplata> redovi = new ArrayList<>(duznici);
            for (KarticaUplata k : uplataService.getZaPovrat(godina.getId(), stanjeNa)) {
                if (redovi.stream().noneMatch(d -> d.prijavaId().equals(k.prijavaId()))) {
                    redovi.add(k);
                }
            }
            duznikaLabel.setText(Integer.toString(s.brojDuznika()));
            ukupanDugLabel.setText(UnosFormat.iznos(s.ukupanDug()));
            naplacenoNaslov.setText("NAPLAĆENO U " + Mjeseci.rimski(s.mjesec().getMonthValue()));
            naplacenoLabel.setText(UnosFormat.iznos(s.naplacenoUMjesecu()));
            dugovanja.getItems().setAll(redovi);
        } catch (PoslovnoPraviloException e) {
            duznici = List.of();
            dugovanja.getItems().clear();
            dugovanja.setPlaceholder(new Label(e.getMessage()));
        }
    }

    /** Kartica studenta: svi mjeseci s obavezom, uplatom, datumom i priznanicom. */
    private void prikaziKarticu(KarticaUplata k) {
        GridPane g = new GridPane();
        g.setHgap(16);
        g.setVgap(4);
        g.addRow(0, naslov("MJ."), naslov("OBAVEZA"), naslov("UPLAĆENO"), naslov("DATUM"), naslov("PRIZNANICA"));
        int red = 1;
        for (MjesecUplate mu : k.mjeseci()) {
            if (!mu.imaObavezu() && mu.uplata() == null) {
                continue;
            }
            String uplaceno = mu.uplata() != null ? UnosFormat.iznos(mu.uplaceno())
                    : mu.stanje() == StanjeMjeseca.NIJE_DOSPJELO ? "nije dospjelo" : "0,00";
            g.addRow(red++, new Label(Mjeseci.rimski(mu.mjesec())), new Label(UnosFormat.iznos(mu.obaveza())),
                    new Label(uplaceno),
                    new Label(mu.uplata() == null ? "" : UnosFormat.datum(mu.uplata().getDatumUplate())),
                    new Label(mu.uplata() == null || mu.uplata().getBrojPriznanice() == null ? ""
                            : mu.uplata().getBrojPriznanice()));
        }
        Label dug = new Label(UnosFormat.km(k.dug()));
        dug.getStyleClass().add(k.isDuznik() ? "celija-dug" : "celija-ok");
        g.addRow(red, naslov("Dug na " + UnosFormat.datum(k.stanjeNa())), new Label(), dug);

        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(dugovanja.getScene().getWindow());
        d.setTitle("Kartica uplata");
        d.setHeaderText(UnosUplateDijalogController.opisStudenta(k));
        d.getDialogPane().getStylesheets().addAll(matrica.getScene().getRoot().getStylesheets());
        d.getDialogPane().getStylesheets().add(getClass().getResource("/css/uplate.css").toExternalForm());
        d.getDialogPane().setContent(g);
        d.getDialogPane().getButtonTypes().add(AlertUtil.ZATVORI);
        d.showAndWait();
    }

    /** "Za povrat 165,00 KM (VI): uplata poslije razduženja." */
    static String tekstPovrata(KarticaUplata k) {
        return "Za povrat " + UnosFormat.km(k.zaPovrat()) + " (" + Mjeseci.lista(k.mjeseciZaPovrat())
                + "): uplata za mjesec poslije razduženja " + UnosFormat.datum(k.datumRazduzenja()) + ".";
    }

    private static Label naslov(String tekst) {
        Label l = new Label(tekst);
        l.getStyleClass().add("kartica-naslov");
        return l;
    }

    private static TableColumn<RedMatrice, String> kolona(String naslov, double sirina,
                                                          Function<RedMatrice, String> vrijednost) {
        TableColumn<RedMatrice, String> k = new TableColumn<>(naslov);
        k.setPrefWidth(sirina);
        k.setSortable(false);
        k.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(vrijednost.apply(c.getValue())));
        CelijaPunogTeksta.tekstZaSirinu(k, vrijednost);
        k.setCellFactory(kol -> new CelijaPunogTeksta<>() {
            @Override
            protected void updateItem(String tekst, boolean prazno) {
                super.updateItem(tekst, prazno);
                setText(prazno ? null : tekst);
            }
        });
        return k;
    }
}
