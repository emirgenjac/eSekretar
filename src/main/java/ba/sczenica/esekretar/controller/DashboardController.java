package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.controller.StudentiController.BrziFilter;
import ba.sczenica.esekretar.model.DashboardPodaci;
import ba.sczenica.esekretar.model.Mjeseci;
import ba.sczenica.esekretar.model.Notifikacija;
import ba.sczenica.esekretar.model.PopunjenostSprata;
import ba.sczenica.esekretar.model.RedListeCekanja;
import ba.sczenica.esekretar.model.SobeSazetak;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.UplateMjeseca;
import ba.sczenica.esekretar.report.Formatiranje;
import ba.sczenica.esekretar.service.BackupNotifikacijaPravilo;
import ba.sczenica.esekretar.service.DashboardService;
import ba.sczenica.esekretar.service.NotifikacijaPravilaStudenata;
import ba.sczenica.esekretar.service.NotifikacijaService;
import ba.sczenica.esekretar.service.UplataService;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.StackedBarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Dashboard (M-05, mockup D05-09): kartice, četiri grafikona, prvih 5 s liste čekanja i nepročitane
 * obavijesti, sve za aktivnu AG. Podaci se učitavaju u pozadini (NFR-04) svaki put kad se ekran otvori
 * ili klikne Osvježi; prije toga se provjere NOT pravila za studente, pa su obavijesti svježe.
 */
public class DashboardController {

    private static final Logger log = LoggerFactory.getLogger(DashboardController.class);
    private static final int PRVIH_NA_LISTI = 5;

    private final DashboardService dashboardService;
    private final NotifikacijaPravilaStudenata pravila;
    private final NotifikacijaService notifikacije;

    private Runnable naSobe = () -> { };
    private Runnable naUplate = () -> { };
    private Runnable naListuCekanja = () -> { };
    private Runnable naBackup = () -> { };
    private Consumer<BrziFilter> naStudente = f -> { };
    private Consumer<Long> naOtvoriStudenta = id -> { };

    @FXML
    private Label lblStanje;
    @FXML
    private Label lblPoruka;
    @FXML
    private Button btnOsvjezi;
    @FXML
    private VBox sadrzaj;
    @FXML
    private Label lblPopunjenost;
    @FXML
    private ProgressBar pbPopunjenost;
    @FXML
    private Label lblPopunjenostDetalj;
    @FXML
    private Label lblSlobodno;
    @FXML
    private Label lblSlobodnoDetalj;
    @FXML
    private Label lblNaListi;
    @FXML
    private Label lblNaListiDetalj;
    @FXML
    private Label lblStrani;
    @FXML
    private Label lblStraniDetalj;
    @FXML
    private Label lblDug;
    @FXML
    private Label lblDugDetalj;
    @FXML
    private StackedBarChart<Number, String> grafSpratovi;
    @FXML
    private BarChart<String, Number> grafUplate;
    @FXML
    private VBox boxUplateMjeseci;
    @FXML
    private GridPane gridLista;
    @FXML
    private Label lblListaJos;
    @FXML
    private Label lblStatusiNaslov;
    @FXML
    private BarChart<Number, String> grafStatusi;
    @FXML
    private LineChart<String, Number> grafDug;
    @FXML
    private VBox boxObavijesti;

    public DashboardController(AppContext appContext) {
        this(appContext.dashboardService(), appContext.notifikacijaPravilaStudenata(),
                appContext.notifikacijaService());
    }

    public DashboardController(DashboardService dashboardService, NotifikacijaPravilaStudenata pravila,
                               NotifikacijaService notifikacije) {
        this.dashboardService = Objects.requireNonNull(dashboardService);
        this.pravila = Objects.requireNonNull(pravila);
        this.notifikacije = Objects.requireNonNull(notifikacije);
    }

    public void setNaSobe(Runnable naSobe) {
        this.naSobe = Objects.requireNonNull(naSobe);
    }

    public void setNaUplate(Runnable naUplate) {
        this.naUplate = Objects.requireNonNull(naUplate);
    }

    public void setNaListuCekanja(Runnable naListuCekanja) {
        this.naListuCekanja = Objects.requireNonNull(naListuCekanja);
    }

    public void setNaBackup(Runnable naBackup) {
        this.naBackup = Objects.requireNonNull(naBackup);
    }

    public void setNaStudente(Consumer<BrziFilter> naStudente) {
        this.naStudente = Objects.requireNonNull(naStudente);
    }

    public void setNaOtvoriStudenta(Consumer<Long> naOtvoriStudenta) {
        this.naOtvoriStudenta = Objects.requireNonNull(naOtvoriStudenta);
    }

    @FXML
    private void initialize() {
        grafSpratovi.getStyleClass().add("dsh-vodoravno");
        grafStatusi.getStyleClass().add("dsh-vodoravno");
        NumberAxis cijeliBrojevi = (NumberAxis) grafSpratovi.getXAxis();
        cijeliBrojevi.setTickLabelFormatter(CIJELI);
        ((NumberAxis) grafStatusi.getXAxis()).setTickLabelFormatter(CIJELI);
        ((NumberAxis) grafUplate.getYAxis()).setTickLabelFormatter(KM_BEZ_DECIMALA);
        ((NumberAxis) grafDug.getYAxis()).setTickLabelFormatter(KM_BEZ_DECIMALA);
        ucitaj();
    }

    @FXML
    private void onOsvjezi() {
        ucitaj();
    }

    @FXML
    private void onSobe() {
        naSobe.run();
    }

    @FXML
    private void onUplate() {
        naUplate.run();
    }

    @FXML
    private void onListaCekanja() {
        naListuCekanja.run();
    }

    private record Ucitano(Optional<DashboardPodaci> podaci, List<Notifikacija> obavijesti) {
    }

    private void ucitaj() {
        btnOsvjezi.setDisable(true);
        lblStanje.setText("Učitavanje…");
        Task<Ucitano> task = new Task<>() {
            @Override
            protected Ucitano call() {
                try {
                    pravila.provjeri();
                } catch (RuntimeException e) {
                    // Obavijesti nisu bitnije od samog dashboarda.
                    log.warn("Provjera NOT pravila za studente nije uspjela", e);
                }
                Optional<DashboardPodaci> podaci = dashboardService.ucitaj();
                List<Notifikacija> neprocitane = notifikacije.lista().stream().filter(n -> !n.isProcita()).toList();
                return new Ucitano(podaci, neprocitane);
            }
        };
        task.setOnSucceeded(e -> {
            btnOsvjezi.setDisable(false);
            prikazi(task.getValue());
        });
        task.setOnFailed(e -> {
            btnOsvjezi.setDisable(false);
            log.error("Dashboard nije učitan", task.getException());
            lblStanje.setText("");
            poruka("Dashboard nije učitan: " + task.getException().getMessage());
        });
        Thread nit = new Thread(task, "dashboard");
        nit.setDaemon(true);
        nit.start();
    }

    private void prikazi(Ucitano u) {
        if (u.podaci().isEmpty()) {
            lblStanje.setText("");
            prikaziSadrzaj(false);
            poruka("Nema aktivne akademske godine. Postavi je na ekranu \"Akad. godine / cijena\".");
            return;
        }
        DashboardPodaci d = u.podaci().get();
        prikaziSadrzaj(true);
        lblStanje.setText("AG " + d.nazivGodine() + " · stanje " + Formatiranje.datum(d.stanjeNa()));
        if (d.cijenaUnesena()) {
            lblPoruka.setVisible(false);
            lblPoruka.setManaged(false);
        } else {
            poruka("Za AG " + d.nazivGodine() + " nije unesena cijena smještaja, pa uplate i dug nisu "
                    + "izračunati. Cijena se unosi na ekranu \"Akad. godine / cijena\".");
        }
        prikaziKartice(d);
        prikaziSpratove(d.spratovi());
        prikaziUplate(d.uplate());
        prikaziListu(d);
        prikaziStatuse(d);
        prikaziDug(d);
        prikaziObavijesti(u.obavijesti());
    }

    private void prikaziSadrzaj(boolean vidljiv) {
        sadrzaj.setVisible(vidljiv);
        sadrzaj.setManaged(vidljiv);
    }

    private void poruka(String tekst) {
        lblPoruka.setText(tekst);
        lblPoruka.setVisible(true);
        lblPoruka.setManaged(true);
    }

    // --- kartice ---

    private void prikaziKartice(DashboardPodaci d) {
        SobeSazetak s = d.sobe();
        lblPopunjenost.setText(s.popunjenostProcenat() + " %");
        pbPopunjenost.setProgress(s.mjesta() == 0 ? 0 : (double) s.zauzeto() / s.mjesta());
        lblPopunjenostDetalj.setText(s.zauzeto() + " od " + s.mjesta() + " mjesta");

        lblSlobodno.setText(String.valueOf(s.slobodno()));
        lblSlobodnoDetalj.setText("za muškarce " + s.slobodnoMuska() + " · za žene " + s.slobodnoZenska());

        lblNaListi.setText(String.valueOf(d.brojNaListi()));
        lblNaListiDetalj.setText("M " + d.naListi(Spol.M) + " · Ž " + d.naListi(Spol.Z));

        lblStrani.setText(String.valueOf(d.strani()));
        lblStraniDetalj.getStyleClass().remove("dsh-upozorenje");
        if (d.straniBoravakIstice() > 0) {
            lblStraniDetalj.setText("boravak ističe: " + d.straniBoravakIstice());
            lblStraniDetalj.getStyleClass().add("dsh-upozorenje");
        } else {
            lblStraniDetalj.setText("boravak uredan (" + NotifikacijaPravilaStudenata.DANA_DO_ISTEKA + " dana)");
        }

        lblDug.getStyleClass().remove("dsh-lose");
        if (!d.cijenaUnesena()) {
            lblDug.setText("—");
            lblDugDetalj.setText("AG nema cijenu smještaja");
            return;
        }
        lblDug.setText(Formatiranje.iznos(d.dospjeliDug()) + " KM");
        if (d.dospjeliDug().signum() > 0) {
            lblDug.getStyleClass().add("dsh-lose");
        }
        if (d.posljednjiZavrseniMjesec() == null) {
            lblDugDetalj.setText("nijedan mjesec AG još nije završen");
        } else {
            String od = d.uplate().isEmpty() ? "" : d.uplate().getFirst().oznaka();
            String doM = Mjeseci.rimski(d.posljednjiZavrseniMjesec().getMonthValue());
            String period = od.equals(doM) || od.isEmpty() ? doM : od + "–" + doM;
            lblDugDetalj.setText(d.duzniciDospjelo() == 0 ? "svi su platili mjesece " + period
                    : d.duzniciDospjelo() + " " + NotifikacijaPravilaStudenata.studenata(d.duzniciDospjelo())
                    + ", završeni mjeseci " + period);
        }
    }

    // --- grafikoni ---

    /**
     * Zauzeto i slobodno po spratu. Kategorije dolaze iz podataka: s ručno postavljenom listom kategorija
     * vodoravna os nije crtala nazive. Os ih crta odozdo, pa spratovi idu obrnuto da prizemlje bude gore.
     */
    private void prikaziSpratove(List<PopunjenostSprata> spratovi) {
        List<PopunjenostSprata> odozdo = new ArrayList<>(spratovi);
        Collections.reverse(odozdo);
        XYChart.Series<Number, String> zauzeto = new XYChart.Series<>();
        zauzeto.setName("zauzeto");
        XYChart.Series<Number, String> slobodno = new XYChart.Series<>();
        slobodno.setName("slobodno");
        for (PopunjenostSprata p : odozdo) {
            zauzeto.getData().add(new XYChart.Data<>(p.zauzeto(), p.naziv()));
            slobodno.getData().add(new XYChart.Data<>(p.slobodno(), p.naziv()));
        }
        grafSpratovi.getData().setAll(List.of(zauzeto, slobodno));
        for (int i = 0; i < odozdo.size(); i++) {
            PopunjenostSprata p = odozdo.get(i);
            String tekst = p.naziv() + ": zauzeto " + p.zauzeto() + " od " + p.mjesta() + ", slobodno " + p.slobodno();
            tooltip(zauzeto.getData().get(i), tekst);
            tooltip(slobodno.getData().get(i), tekst);
        }
    }

    /** Obaveza i uplaćeno za mjesece X..VII; ispod su brojke za mjesece koji su počeli. */
    private void prikaziUplate(List<UplateMjeseca> mjeseci) {
        CategoryAxis os = (CategoryAxis) grafUplate.getXAxis();
        os.setAutoRanging(false);
        os.setCategories(FXCollections.observableArrayList(mjeseci.stream().map(UplateMjeseca::oznaka).toList()));

        XYChart.Series<String, Number> obaveza = new XYChart.Series<>();
        obaveza.setName("obaveza");
        XYChart.Series<String, Number> uplaceno = new XYChart.Series<>();
        uplaceno.setName("uplaćeno");
        for (UplateMjeseca m : mjeseci) {
            obaveza.getData().add(new XYChart.Data<>(m.oznaka(), m.obaveza()));
            uplaceno.getData().add(new XYChart.Data<>(m.oznaka(), m.uplaceno()));
        }
        grafUplate.getData().setAll(List.of(obaveza, uplaceno));

        boxUplateMjeseci.getChildren().clear();
        UplateMjeseca tekuci = mjeseci.stream().filter(UplateMjeseca::poceo).reduce((a, b) -> b).orElse(null);
        for (int i = 0; i < mjeseci.size(); i++) {
            UplateMjeseca m = mjeseci.get(i);
            String tekst = m.oznaka() + ": obaveza " + Formatiranje.iznos(m.obaveza()) + " KM, uplaćeno "
                    + Formatiranje.iznos(m.uplaceno()) + " KM";
            tooltip(obaveza.getData().get(i), tekst);
            tooltip(uplaceno.getData().get(i), tekst);
            if (m.poceo()) {
                boxUplateMjeseci.getChildren().add(redUplate(m, m == tekuci));
            }
        }
    }

    private static HBox redUplate(UplateMjeseca m, boolean uToku) {
        Label mjesec = new Label(m.oznaka() + (uToku ? " (u toku)" : ""));
        Region razmak = new Region();
        HBox.setHgrow(razmak, Priority.ALWAYS);
        Label uplaceno = new Label(Formatiranje.iznos(m.uplaceno()));
        Label od = new Label("od " + Formatiranje.iznos(m.obaveza()) + " KM");
        od.getStyleClass().add("dsh-sitno");
        od.setMinWidth(110);
        od.setAlignment(Pos.CENTER_RIGHT);
        HBox red = new HBox(8, mjesec, razmak, uplaceno, od);
        red.setAlignment(Pos.BASELINE_LEFT);
        return red;
    }

    /** Statusi redom kao u procesu (prijavljen → iseljen), prvi gore. */
    private void prikaziStatuse(DashboardPodaci d) {
        lblStatusiNaslov.setText("PRIJAVE PO STATUSU (" + d.brojPrijava() + ")");
        // Kao kod spratova: kategorije iz podataka, odozdo, pa statusi idu obrnutim redom.
        List<StatusPrijave> statusi = new ArrayList<>(List.of(StatusPrijave.values()));
        Collections.reverse(statusi);
        XYChart.Series<Number, String> serija = new XYChart.Series<>();
        serija.setName("prijave");
        for (StatusPrijave s : statusi) {
            serija.getData().add(new XYChart.Data<>(d.prijavePoStatusu().get(s), s.getOpis()));
        }
        grafStatusi.getData().setAll(List.of(serija));
        for (XYChart.Data<Number, String> t : serija.getData()) {
            tooltip(t, t.getYValue() + ": " + t.getXValue());
        }
    }

    /** Kumulativni dug po mjesecima koji su počeli; os pokazuje cijelu AG. */
    private void prikaziDug(DashboardPodaci d) {
        CategoryAxis os = (CategoryAxis) grafDug.getXAxis();
        os.setAutoRanging(false);
        os.setCategories(FXCollections.observableArrayList(d.uplate().stream().map(UplateMjeseca::oznaka).toList()));
        XYChart.Series<String, Number> serija = new XYChart.Series<>();
        serija.setName("dug");
        List<BigDecimal> tacke = d.kumulativniDug();
        for (int i = 0; i < tacke.size(); i++) {
            serija.getData().add(new XYChart.Data<>(d.uplate().get(i).oznaka(), tacke.get(i)));
        }
        grafDug.getData().setAll(List.of(serija));
        for (XYChart.Data<String, Number> t : serija.getData()) {
            tooltip(t, "Dug do kraja " + t.getXValue() + ": " + Formatiranje.iznos((BigDecimal) t.getYValue()) + " KM");
        }
    }

    // --- lista čekanja i obavijesti ---

    private void prikaziListu(DashboardPodaci d) {
        gridLista.getChildren().clear();
        gridLista.getColumnConstraints().setAll(new ColumnConstraints(), sirokaKolona(), new ColumnConstraints());
        if (d.brojNaListi() == 0) {
            lblListaJos.setText("Niko nije na listi čekanja.");
            return;
        }
        gridLista.addRow(0, zaglavlje("#"), zaglavlje("STUDENT"), zaglavlje("BOD."));
        int red = 1;
        for (RedListeCekanja r : d.prviNaListi(PRVIH_NA_LISTI)) {
            Label rang = new Label(String.valueOf(r.rang()));
            Label ime = new Label(r.prezime() + " " + r.ime());
            ime.getStyleClass().add("dsh-ime");
            ime.setOnMouseClicked(e -> naOtvoriStudenta.accept(r.studentId()));
            Label spol = new Label(r.spol().toString());
            spol.getStyleClass().addAll("lc-spol", r.spol() == Spol.M ? "lc-spol-m" : "lc-spol-z");
            HBox student = new HBox(6, ime, spol);
            Label bodovi = new Label(r.bodovi() == null ? "—" : Formatiranje.iznos(r.bodovi()));
            GridPane.setHalignment(bodovi, HPos.RIGHT);
            GridPane.setHalignment(rang, HPos.RIGHT);
            gridLista.addRow(red++, rang, student, bodovi);
        }
        int jos = d.brojNaListi() - PRVIH_NA_LISTI;
        lblListaJos.setText(jos > 0 ? "još " + jos + " na listi" : "");
    }

    private static ColumnConstraints sirokaKolona() {
        ColumnConstraints c = new ColumnConstraints();
        c.setHgrow(Priority.ALWAYS);
        return c;
    }

    private static Label zaglavlje(String tekst) {
        Label l = new Label(tekst);
        l.getStyleClass().add("dsh-lista-zaglavlje");
        return l;
    }

    private void prikaziObavijesti(List<Notifikacija> obavijesti) {
        boxObavijesti.getChildren().clear();
        if (obavijesti.isEmpty()) {
            Label nema = new Label("Nema nepročitanih obavijesti.");
            nema.getStyleClass().add("dsh-sitno");
            boxObavijesti.getChildren().add(nema);
            return;
        }
        for (Notifikacija n : obavijesti) {
            Veza veza = veza(n.getTip());
            Label badge = new Label(veza.oznaka());
            badge.getStyleClass().addAll("dsh-badge", veza.stil());
            badge.setMinWidth(Region.USE_PREF_SIZE);
            Label tekst = new Label(n.getPoruka() == null ? n.getNaslov() : n.getPoruka());
            tekst.setWrapText(true);
            tekst.setMinHeight(Region.USE_PREF_SIZE);
            VBox stavka = new VBox(4, badge, tekst);
            if (veza.akcija() != null) {
                Hyperlink link = new Hyperlink(veza.ekran() + " →");
                link.setPadding(Insets.EMPTY);
                link.setOnAction(e -> veza.akcija().run());
                stavka.getChildren().add(link);
            }
            boxObavijesti.getChildren().add(stavka);
        }
    }

    /** Kuda vodi obavijest: oznaka (badge), stil, naziv ekrana i akcija. */
    private record Veza(String oznaka, String stil, String ekran, Runnable akcija) {
    }

    private Veza veza(String tip) {
        return switch (tip) {
            case UplataService.KLJUC_NEPLACEN -> new Veza("uplate", "dsh-badge-greska", "Uplate", naUplate);
            case BackupNotifikacijaPravilo.KLJUC -> new Veza("backup", "dsh-badge-upozorenje", "Backup", naBackup);
            case NotifikacijaPravilaStudenata.LISTA_CEKANJA ->
                    new Veza("lista čekanja", "dsh-badge-info", "Lista čekanja", naListuCekanja);
            case NotifikacijaPravilaStudenata.BORAVAK ->
                    new Veza("boravak", "dsh-badge-upozorenje", "Strani studenti", () -> naStudente.accept(BrziFilter.STRANI));
            case NotifikacijaPravilaStudenata.BEZ_FOTOGRAFIJE -> new Veza("foto", "dsh-badge-neutral", "Studenti",
                    () -> naStudente.accept(BrziFilter.BEZ_FOTOGRAFIJE));
            case NotifikacijaPravilaStudenata.UVJERENJA -> new Veza("uvjerenja", "dsh-badge-neutral", "Studenti",
                    () -> naStudente.accept(BrziFilter.NEDOSTAJU_UVJERENJA));
            default -> new Veza(tip.toLowerCase(), "dsh-badge-neutral", null, null);
        };
    }

    // --- pomoćne ---

    /** Tooltip na traci ili tački; čvor postoji tek kad je podatak u grafikonu. */
    private static void tooltip(XYChart.Data<?, ?> podatak, String tekst) {
        Node cvor = podatak.getNode();
        if (cvor != null) {
            Tooltip.install(cvor, new Tooltip(tekst));
        } else {
            podatak.nodeProperty().addListener((o, s, n) -> {
                if (n != null) {
                    Tooltip.install(n, new Tooltip(tekst));
                }
            });
        }
    }

    private static final StringConverter<Number> CIJELI = new StringConverter<>() {
        @Override
        public String toString(Number n) {
            return n.doubleValue() == Math.rint(n.doubleValue()) ? String.valueOf(n.intValue()) : "";
        }

        @Override
        public Number fromString(String s) {
            return Integer.valueOf(s);
        }
    };

    private static final StringConverter<Number> KM_BEZ_DECIMALA = new StringConverter<>() {
        @Override
        public String toString(Number n) {
            DecimalFormatSymbols s = new DecimalFormatSymbols();
            s.setGroupingSeparator('.');
            return new DecimalFormat("#,##0", s).format(n.doubleValue());
        }

        @Override
        public Number fromString(String s) {
            return Double.valueOf(s.replace(".", ""));
        }
    };
}
