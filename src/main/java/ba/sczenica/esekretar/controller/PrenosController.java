package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.KandidatZaPrenos;
import ba.sczenica.esekretar.model.RezultatPrenosa;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.PrenosService;
import ba.sczenica.esekretar.service.ValidacijaException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * Čarobnjak prenosa u novu AG (M-04, FR-13): 1. odabir studenata (D05-07), 2. potvrda (D05-08), 3. rezultat.
 * Sve upisuje {@link PrenosService#prenesi} u jednoj transakciji.
 */
public class PrenosController {

    private static final String SVI_FAKULTETI = "Fakultet: svi";

    /** Red tabele: kandidat i kvačica "prenijeti". */
    static final class Red {
        final KandidatZaPrenos k;
        final BooleanProperty odabran = new SimpleBooleanProperty();

        Red(KandidatZaPrenos k) {
            this.k = k;
            // Mockup D05-07: primljeni i iseljeni su odabrani, završna godina i oni s prijavom u cilju nisu.
            odabran.set(k.mozeSePrenijeti() && k.primljenIliIseljen() && !k.zavrsnaGodina());
        }
    }

    private final PrenosService prenosService;
    private Runnable naGodine;
    private int korak = 1;
    /** Dok se mijenja izbor "U AG" iz koda, listener ne učitava kandidate drugi put. */
    private boolean puniGodine;
    private final ObservableList<Red> redovi = FXCollections.observableArrayList(
            r -> new Observable[]{r.odabran});
    private final FilteredList<Red> vidljivi = new FilteredList<>(redovi);

    @FXML private Label lblKorak1;
    @FXML private Label lblKorak2;
    @FXML private Label lblKorak3;
    @FXML private HBox boxFilteri;
    @FXML private ComboBox<AkademskaGodina> cbIz;
    @FXML private ComboBox<AkademskaGodina> cbU;
    @FXML private ComboBox<String> cbFakultet;
    @FXML private CheckBox chkSamoPrimljeni;
    @FXML private Label lblSta;
    @FXML private HBox boxOpcije;
    @FXML private CheckBox chkGodinaPlus;
    @FXML private CheckBox chkSoba;
    @FXML private TableView<Red> tabela;
    @FXML private TableColumn<Red, Red> colOdabir;
    @FXML private TableColumn<Red, String> colStudent;
    @FXML private TableColumn<Red, String> colFakultet;
    @FXML private TableColumn<Red, String> colGodina;
    @FXML private TableColumn<Red, KandidatZaPrenos> colStatus;
    @FXML private TableColumn<Red, KandidatZaPrenos> colNapomena;
    @FXML private Label lblPrazno;
    @FXML private VBox boxPotvrda;
    @FXML private Label lblPotvrdaNaslov;
    @FXML private Label lblPrenosiSe;
    @FXML private Label lblNijeOdabrano;
    @FXML private Label lblPreskoceno;
    @FXML private Label lblGodinaStudija;
    @FXML private Label lblNapomenaPrijave;
    @FXML private Label lblGreska;
    @FXML private VBox boxRezultat;
    @FXML private Label lblRezultat;
    @FXML private Label lblRezultatDetalji;
    @FXML private Label lblRezultatDalje;
    @FXML private Button btnGodine;
    @FXML private Label lblOdabrano;
    @FXML private Button btnOtkazi;
    @FXML private Button btnNazad;
    @FXML private Button btnDalje;

    public PrenosController(AppContext appContext) {
        this(appContext.prenosService());
    }

    public PrenosController(PrenosService prenosService) {
        this.prenosService = Objects.requireNonNull(prenosService);
    }

    /** Dugme "Akad. godine / cijena" u koraku 3 i kad ciljna AG ne postoji. */
    public void setNaGodine(Runnable naGodine) {
        this.naGodine = naGodine;
    }

    @FXML
    private void initialize() {
        StringConverter<AkademskaGodina> naziv = new StringConverter<>() {
            @Override
            public String toString(AkademskaGodina g) {
                return g == null ? "" : g.getNaziv() + (g.isAktivna() ? " (aktivna)" : "");
            }

            @Override
            public AkademskaGodina fromString(String s) {
                return null;
            }
        };
        cbIz.setConverter(naziv);
        cbU.setConverter(naziv);
        pripremiTabelu();

        cbIz.getItems().setAll(prenosService.getGodine());
        cbIz.setValue(cbIz.getItems().stream().filter(AkademskaGodina::isAktivna).findFirst()
                .orElse(cbIz.getItems().isEmpty() ? null : cbIz.getItems().getFirst()));
        cbIz.valueProperty().addListener((o, s, n) -> ucitajCiljne());
        cbU.valueProperty().addListener((o, s, n) -> {
            if (!puniGodine) {
                ucitajKandidate();
            }
        });
        cbFakultet.valueProperty().addListener((o, s, n) -> filtriraj());
        chkSamoPrimljeni.selectedProperty().addListener((o, s, n) -> filtriraj());
        redovi.addListener((ListChangeListener<Red>) c -> osvjeziDugmad());
        ucitajCiljne();
        prikaziKorak(1);
    }

    private void pripremiTabelu() {
        tabela.setItems(vidljivi);
        tabela.setEditable(true);

        CheckBox sviCb = new CheckBox();
        sviCb.setOnAction(e -> vidljivi.stream().filter(r -> r.k.mozeSePrenijeti())
                .forEach(r -> r.odabran.set(sviCb.isSelected())));
        colOdabir.setGraphic(sviCb);
        colOdabir.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colOdabir.setCellFactory(k -> new TableCell<>() {
            private final CheckBox cb = new CheckBox();
            private Red vezan;

            @Override
            protected void updateItem(Red r, boolean prazno) {
                super.updateItem(r, prazno);
                if (vezan != null) {
                    cb.selectedProperty().unbindBidirectional(vezan.odabran);
                    vezan = null;
                }
                if (prazno || r == null) {
                    setGraphic(null);
                    return;
                }
                vezan = r;
                cb.selectedProperty().bindBidirectional(r.odabran);
                cb.setDisable(!r.k.mozeSePrenijeti());
                setGraphic(cb);
            }
        });
        colStudent.setCellValueFactory(c -> tekst(c.getValue().k.getPunoIme()));
        colFakultet.setCellValueFactory(c -> tekst(c.getValue().k.fakultet()));
        colGodina.setCellValueFactory(c -> tekst(c.getValue().k.godinaStudijaCiklus()));
        colStatus.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().k));
        colStatus.setCellFactory(k -> new TableCell<>() {
            @Override
            protected void updateItem(KandidatZaPrenos kandidat, boolean prazno) {
                super.updateItem(kandidat, prazno);
                if (prazno || kandidat == null) {
                    setGraphic(null);
                    return;
                }
                Label l = new Label(kandidat.status().getOpis());
                l.getStyleClass().addAll("stu-badge", "stu-badge-" + kandidat.status().name().toLowerCase());
                setGraphic(l);
            }
        });
        colNapomena.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().k));
        colNapomena.setCellFactory(k -> new TableCell<>() {
            @Override
            protected void updateItem(KandidatZaPrenos kandidat, boolean prazno) {
                super.updateItem(kandidat, prazno);
                setGraphic(prazno || kandidat == null ? null : oznake(kandidat));
            }
        });
        tabela.setRowFactory(t -> new TableRow<>() {
            @Override
            protected void updateItem(Red r, boolean prazno) {
                super.updateItem(r, prazno);
                getStyleClass().remove("pr-onemogucen");
                if (!prazno && r != null && !r.k.mozeSePrenijeti()) {
                    getStyleClass().add("pr-onemogucen");
                }
            }
        });
    }

    private HBox oznake(KandidatZaPrenos k) {
        List<Label> l = new ArrayList<>();
        if (!k.mozeSePrenijeti()) {
            l.add(oznaka("već ima prijavu u " + kratko(cbU.getValue()), "pr-oznaka-ima"));
        }
        if (k.zavrsnaGodina()) {
            l.add(oznaka("završna godina (" + k.godinaStudija() + "/" + k.trajanjeStudija() + ")",
                    "pr-oznaka-zavrsna"));
        }
        if (k.imaDug()) {
            l.add(oznaka("dug " + UnosFormat.km(k.dug()), "pr-oznaka-dug"));
        }
        HBox box = new HBox();
        box.getStyleClass().add("pr-oznake");
        box.getChildren().setAll(l);
        return box;
    }

    private static Label oznaka(String tekst, String stil) {
        Label l = new Label(tekst);
        l.getStyleClass().addAll("stu-badge", stil);
        return l;
    }

    /** "2027/2028" -> "27/28", kao u mockupu. */
    static String kratko(AkademskaGodina g) {
        if (g == null) {
            return "";
        }
        String[] d = g.getNaziv().split("/");
        return d.length == 2 && d[0].length() == 4 && d[1].length() == 4
                ? d[0].substring(2) + "/" + d[1].substring(2) : g.getNaziv();
    }

    private void ucitajCiljne() {
        AkademskaGodina iz = cbIz.getValue();
        List<AkademskaGodina> ciljne = iz == null ? List.of() : prenosService.getCiljneGodine(iz.getId());
        puniGodine = true;
        cbU.getItems().setAll(ciljne);
        cbU.setValue(ciljne.isEmpty() ? null : ciljne.getFirst());
        puniGodine = false;
        ucitajKandidate();
    }

    private void ucitajKandidate() {
        AkademskaGodina iz = cbIz.getValue();
        AkademskaGodina u = cbU.getValue();
        chkSoba.setText(iz == null ? "Soba u napomenu nove prijave"
                : "Soba iz " + iz.getNaziv() + " u napomenu nove prijave");
        lblSta.setText("Prenosi se: student, broj kartice, fakultet, godina studija, trajanje, godina upisa.  "
                + "Ne prenosi se: broj ugovora, uvjerenja, soba, uplate, bodovi.\n"
                + "Nova prijava dobija status „prijavljen“ i vezu na prijavu iz "
                + (iz == null ? "izvorne AG" : iz.getNaziv()) + ". Godinu studija provjeriti poslije prenosa.");
        if (iz == null || u == null) {
            redovi.clear();
            lblPrazno.setText(iz == null ? "Nema akademskih godina."
                    : "Nema akademske godine poslije " + iz.getNaziv()
                    + ". Napravite je na ekranu „Akad. godine / cijena“, pa se vratite na prenos.");
            cbFakultet.getItems().setAll(SVI_FAKULTETI);
            cbFakultet.setValue(SVI_FAKULTETI);
            osvjeziDugmad();
            return;
        }
        try {
            redovi.setAll(prenosService.getKandidati(iz.getId(), u.getId()).stream().map(Red::new).toList());
        } catch (PoslovnoPraviloException e) {
            redovi.clear();
            lblPrazno.setText(e.getMessage());
            return;
        }
        List<String> fakulteti = new ArrayList<>();
        fakulteti.add(SVI_FAKULTETI);
        redovi.stream().map(r -> r.k.fakultet()).filter(Objects::nonNull).distinct()
                .sorted(Comparator.naturalOrder()).forEach(fakulteti::add);
        cbFakultet.getItems().setAll(fakulteti);
        cbFakultet.setValue(SVI_FAKULTETI);
        filtriraj();
    }

    private void filtriraj() {
        String fakultet = cbFakultet.getValue();
        Predicate<Red> p = r -> !chkSamoPrimljeni.isSelected() || r.k.primljenIliIseljen();
        if (fakultet != null && !SVI_FAKULTETI.equals(fakultet)) {
            p = p.and(r -> fakultet.equals(r.k.fakultet()));
        }
        vidljivi.setPredicate(p);
        AkademskaGodina iz = cbIz.getValue();
        if (!redovi.isEmpty() && vidljivi.isEmpty()) {
            lblPrazno.setText("Nema prijava za izabrane filtere.");
        } else if (redovi.isEmpty() && iz != null && cbU.getValue() != null) {
            lblPrazno.setText("U " + iz.getNaziv() + " nema prijava.");
        }
        osvjeziDugmad();
    }

    private List<Red> zaPrenos() {
        return vidljivi.stream().filter(r -> r.odabran.get() && r.k.mozeSePrenijeti()).toList();
    }

    private void osvjeziDugmad() {
        int odabrano = zaPrenos().size();
        lblOdabrano.setText(korak == 3 ? "" : "Odabrano " + odabrano + " od " + vidljivi.size());
        btnDalje.setText(korak == 1 ? "Dalje: potvrda (" + odabrano + ")" : "Prenesi (" + odabrano + ")");
        btnDalje.setDisable(odabrano == 0);
    }

    private void prikaziKorak(int novi) {
        korak = novi;
        stilKoraka(lblKorak1, 1);
        stilKoraka(lblKorak2, 2);
        stilKoraka(lblKorak3, 3);
        prikazi(boxPotvrda, korak == 2);
        prikazi(boxRezultat, korak == 3);
        // Potvrda i rezultat već pišu šta se prenosi; bez ovog opisa dugmad ostaju u prozoru i kad je mali.
        prikazi(lblSta, korak == 1);
        prikazi(boxOpcije, korak == 1);
        tabela.setDisable(korak != 1);
        tabela.setOpacity(korak == 1 ? 1 : 0.35);
        boxFilteri.setDisable(korak != 1);
        boxOpcije.setDisable(korak != 1);
        prikazi(btnNazad, korak == 2);
        prikazi(btnDalje, korak != 3);
        prikazi(btnOtkazi, korak != 3);
        sakrijGresku();
        osvjeziDugmad();
    }

    private void stilKoraka(Label l, int broj) {
        l.getStyleClass().removeAll("pr-korak-aktivan", "pr-korak-gotov");
        String tekst = l.getText().replace(" ✓", "");
        if (broj < korak) {
            l.getStyleClass().add("pr-korak-gotov");
            tekst += " ✓";
        } else if (broj == korak) {
            l.getStyleClass().add("pr-korak-aktivan");
        }
        l.setText(tekst);
    }

    @FXML
    private void onDalje() {
        if (korak == 1) {
            popuniPotvrdu();
            prikaziKorak(2);
        } else if (korak == 2) {
            prenesi();
        }
    }

    private void popuniPotvrdu() {
        AkademskaGodina iz = cbIz.getValue();
        AkademskaGodina u = cbU.getValue();
        List<Red> odabrani = zaPrenos();
        long preskoceno = vidljivi.stream().filter(r -> !r.k.mozeSePrenijeti()).count();
        List<Red> nijeOdabrano = vidljivi.stream().filter(r -> r.k.mozeSePrenijeti() && !r.odabran.get()).toList();
        long zavrsna = nijeOdabrano.stream().filter(r -> r.k.zavrsnaGodina()).count();
        long dug = odabrani.stream().filter(r -> r.k.imaDug()).count();

        lblPotvrdaNaslov.setText("Potvrda prenosa · " + iz.getNaziv() + " → " + u.getNaziv());
        lblPrenosiSe.setText(studenata(odabrani.size()) + (dug == 0 ? "" : " (" + dug + " s dugom iz "
                + iz.getNaziv() + ")"));
        List<String> razlozi = new ArrayList<>();
        if (zavrsna > 0) {
            razlozi.add(zavrsna + " završna godina");
        }
        if (nijeOdabrano.size() > zavrsna) {
            razlozi.add((nijeOdabrano.size() - zavrsna) + " ručno isključeno");
        }
        String zasto = razlozi.isEmpty() ? "" : " (" + String.join(", ", razlozi) + ")";
        lblNijeOdabrano.setText(nijeOdabrano.size() + zasto);
        lblPreskoceno.setText(preskoceno == 0 ? "0" : preskoceno + " (već ima prijavu u " + u.getNaziv() + ")");
        lblGodinaStudija.setText(chkGodinaPlus.isSelected() ? "+1 (završna godina ostaje ista)" : "ostaje ista");
        String soba = chkSoba.isSelected() ? ", soba (broj)" : "";
        lblNapomenaPrijave.setText("„Preneseno iz " + iz.getNaziv() + soba + ".“");
    }

    private void prenesi() {
        AkademskaGodina iz = cbIz.getValue();
        AkademskaGodina u = cbU.getValue();
        List<Long> prijave = zaPrenos().stream().map(r -> r.k.prijavaId()).toList();
        RezultatPrenosa rezultat;
        try {
            rezultat = prenosService.prenesi(iz.getId(), u.getId(), prijave,
                    new PrenosService.Opcije(chkGodinaPlus.isSelected(), chkSoba.isSelected()));
        } catch (PoslovnoPraviloException | ValidacijaException e) {
            prikaziGresku("Prenos nije urađen, ništa nije upisano: " + e.getMessage());
            return;
        } catch (RuntimeException e) {
            prikaziGresku("Prenos nije urađen, ništa nije upisano. Greška: " + e.getMessage());
            return;
        }
        lblRezultat.setText("Preneseno " + prijava(rezultat.preneseno()) + " u " + u.getNaziv() + ".");
        lblRezultatDetalji.setText(rezultat.preskoceno() == 0 ? "Nove prijave imaju status „prijavljen“."
                : "Nove prijave imaju status „prijavljen“. Preskočeno: " + rezultat.preskoceno()
                        + " (student je u međuvremenu dobio prijavu u " + u.getNaziv() + ").");
        lblRezultatDalje.setText(u.isAktivna()
                ? "Nove prijave su na ekranu Studenti. Provjerite godinu studija i dodajte ugovor i uvjerenja."
                : "Nove prijave se vide na ekranu Studenti kad " + u.getNaziv() + " postane aktivna (ekran "
                        + "„Akad. godine / cijena“). Tada provjerite godinu studija i dodajte ugovor i uvjerenja.");
        prikazi(btnGodine, naGodine != null);
        prikaziKorak(3);
    }

    static String studenata(int n) {
        int d = n % 100;
        int j = n % 10;
        if (j == 1 && d != 11) {
            return n + " student";
        }
        return n + (j >= 2 && j <= 4 && (d < 12 || d > 14) ? " studenta" : " studenata");
    }

    static String prijava(int n) {
        int d = n % 100;
        int j = n % 10;
        return n + (j >= 2 && j <= 4 && (d < 12 || d > 14) ? " prijave" : " prijava");
    }

    @FXML
    private void onNazad() {
        prikaziKorak(1);
    }

    @FXML
    private void onOtkazi() {
        if (korak == 2) {
            prikaziKorak(1);
            return;
        }
        redovi.forEach(r -> r.odabran.set(r.k.mozeSePrenijeti() && r.k.primljenIliIseljen() && !r.k.zavrsnaGodina()));
    }

    @FXML
    private void onNoviPrenos() {
        ucitajKandidate();
        prikaziKorak(1);
    }

    @FXML
    private void onGodine() {
        if (naGodine != null) {
            naGodine.run();
        }
    }

    private void prikaziGresku(String poruka) {
        lblGreska.setText(poruka);
        prikazi(lblGreska, true);
    }

    private void sakrijGresku() {
        prikazi(lblGreska, false);
    }

    private static void prikazi(Node n, boolean vidljivo) {
        n.setVisible(vidljivo);
        n.setManaged(vidljivo);
    }

    private static ReadOnlyStringWrapper tekst(String s) {
        return new ReadOnlyStringWrapper(s == null ? "" : s);
    }
}
