package ba.sczenica.esekretar.ui;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.controller.AkademskeGodineController;
import ba.sczenica.esekretar.controller.BackupController;
import ba.sczenica.esekretar.controller.DashboardController;
import ba.sczenica.esekretar.controller.GlobalnaPretraga;
import ba.sczenica.esekretar.controller.IzborAktivneGodine;
import ba.sczenica.esekretar.controller.IzvjestajiController;
import ba.sczenica.esekretar.controller.ListaCekanjaController;
import ba.sczenica.esekretar.controller.PostavkeController;
import ba.sczenica.esekretar.controller.PrenosController;
import ba.sczenica.esekretar.controller.SobaDetaljiController;
import ba.sczenica.esekretar.controller.SobeController;
import ba.sczenica.esekretar.controller.StudentFormaController;
import ba.sczenica.esekretar.controller.StudentiController;
import ba.sczenica.esekretar.controller.StudentiController.BrziFilter;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Notifikacija;
import ba.sczenica.esekretar.service.NotifikacijaService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Bounds;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.stage.Popup;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Glavni prozor: navigacija i jedan ekran u sredini. Ekrani ne znaju jedan za drugog;
 * ovdje se spajaju preko callbackova (npr. lista studenata -> kartica studenta).
 */
public class MainController {

    private static final Logger log = LoggerFactory.getLogger(MainController.class);
    private static final String DASHBOARD = "/view/dashboard.fxml";

    private final AppContext appContext;
    private Long aktivnaGodinaId;
    private IzborAktivneGodine izborGodine;
    /** Ekran svake stavke menija; poslije promjene AG u headeru otvara se ponovo trenutni ekran. */
    private final Map<Button, Runnable> ekrani = new LinkedHashMap<>();
    private Button aktivanNav;

    @FXML
    private StackPane sadrzaj;
    @FXML
    private Label statusLabel;
    @FXML
    private ComboBox<AkademskaGodina> cmbGodina;
    @FXML
    private TextField txtPretraga;
    @FXML
    private Button navDashboard;
    @FXML
    private Button navStudenti;
    @FXML
    private Button navCustomUpiti;
    @FXML
    private Button navUvozExcel;
    @FXML
    private Button navListaCekanja;
    @FXML
    private Button navGodine;
    @FXML
    private Button navSobe;
    @FXML
    private Button navUplate;
    @FXML
    private Button navPrenos;
    @FXML
    private Button navIzvjestaji;
    @FXML
    private Button navBackup;
    @FXML
    private Button navKorisnici;
    @FXML
    private Button navHistorija;
    @FXML
    private Button navPostavke;
    @FXML
    private Button btnOdjava;
    @FXML
    private Button btnObavijesti;
    @FXML
    private Label lblUstanova;
    @FXML
    private Label lblToast;

    private PauseTransition toastSakrivanje;

    public MainController(AppContext appContext) {
        this.appContext = appContext;
    }

    @FXML
    private void initialize() {
        boolean prijava = appContext.config().prijavaUkljucena();
        btnOdjava.setVisible(prijava);
        btnOdjava.setManaged(prijava);
        appContext.navigator().primijeniTemu(appContext.postavkeService().trenutnaTema());
        osvjeziUstanovu();
        NotifikacijaService notifikacije = appContext.notifikacijaService();
        notifikacije.postaviSlusaca(n -> Platform.runLater(() -> {
            osvjeziZvonce();
            if (n != null) {
                toast(n.getNaslov() + (n.getPoruka() == null ? "" : ": " + n.getPoruka()));
            }
        }));
        osvjeziZvonce();
        statusLabel.setText(probeDatabase());
        provjeriNeplaceneUplate();
        izborGodine = new IzborAktivneGodine(appContext.akademskaGodinaService(),
                pitanje -> AlertUtil.confirm("Akademska godina", pitanje),
                poruka -> AlertUtil.error("Akademska godina", poruka),
                this::aktivnaGodinaPromijenjena);
        izborGodine.povezi(cmbGodina);
        osvjeziGodinu();
        poveziEkrane();
        new GlobalnaPretraga(txtPretraga, appContext.studentService(), () -> aktivnaGodinaId,
                this::prikaziStudenta);
        // Dashboard je početni ekran (D05-09); on pri otvaranju provjeri i NOT pravila za studente.
        prikaziDashboard();
    }

    @FXML
    private void onDashboard() {
        prikaziDashboard();
    }

    @FXML
    private void onStudenti() {
        prikaziStudente();
    }

    @FXML
    private void onCustomUpiti() {
        prikazi("/view/custom-upit.fxml", navCustomUpiti);
    }

    @FXML
    private void onUvozExcel() {
        prikazi("/view/uvoz-excel.fxml", navUvozExcel);
    }

    @FXML
    private void onListaCekanja() {
        prikaziListuCekanja();
    }

    @FXML
    private void onOdjava() {
        appContext.authService().odjavi();
        appContext.navigator().showLogin();
    }

    @FXML
    private void onGodine() {
        AkademskeGodineController c = prikazi("/view/akademske-godine.fxml", navGodine);
        c.setOnAktivnaPromijenjena(this::osvjeziGodinu);
    }

    @FXML
    private void onSobe() {
        prikaziSobe();
    }

    @FXML
    private void onUplate() {
        prikazi("/view/uplate.fxml", navUplate);
    }

    @FXML
    private void onPrenos() {
        PrenosController c = prikazi("/view/prenos.fxml", navPrenos);
        c.setNaGodine(this::onGodine);
    }

    @FXML
    private void onIzvjestaji() {
        IzvjestajiController c = prikazi("/view/izvjestaji.fxml", navIzvjestaji);
        c.setNaOtvoriStudenta(this::prikaziStudenta);
    }

    @FXML
    private void onBackup() {
        BackupController c = prikazi("/view/backup.fxml", navBackup);
        c.postavi(appContext.backupService(), appContext.excelUvozService(), () -> {
            if (appContext.config().prijavaUkljucena()) {
                appContext.authService().odjavi();
                appContext.navigator().showLogin();
            } else {
                appContext.navigator().showMain();
            }
        });
    }

    @FXML
    private void onKorisnici() {
        prikazi("/view/korisnici.fxml", navKorisnici);
    }

    @FXML
    private void onHistorija() {
        prikazi("/view/historija-promjena.fxml", navHistorija);
    }

    @FXML
    private void onPostavke() {
        PostavkeController c = prikazi("/view/postavke.fxml", navPostavke);
        c.setOnSacuvano(this::osvjeziUstanovu);
    }

    @FXML
    private void onObavijesti() {
        ListView<Notifikacija> lista = new ListView<>();
        lista.setPrefWidth(380);
        lista.setPrefHeight(240);
        lista.getItems().setAll(appContext.notifikacijaService().lista());
        lista.setPlaceholder(new Label("Nema obavijesti."));
        lista.setCellFactory(v -> new ListCell<>() {
            @Override
            protected void updateItem(Notifikacija n, boolean prazno) {
                super.updateItem(n, prazno);
                if (prazno || n == null) {
                    setText(null);
                    return;
                }
                String tekst = n.getNaslov() + (n.getPoruka() == null ? "" : "\n" + n.getPoruka());
                setText(n.isProcita() ? tekst : "● " + tekst);
            }
        });
        lista.setOnMouseClicked(e -> {
            Notifikacija n = lista.getSelectionModel().getSelectedItem();
            if (n != null && !n.isProcita()) {
                appContext.notifikacijaService().oznaciProcitano(n.getId());
                lista.getItems().setAll(appContext.notifikacijaService().lista());
            }
        });
        Popup popup = new Popup();
        popup.setAutoHide(true);
        popup.getContent().add(lista);
        Bounds granice = btnObavijesti.localToScreen(btnObavijesti.getBoundsInLocal());
        popup.show(btnObavijesti, granice.getMinX(), granice.getMaxY());
    }

    private void prikaziSobe() {
        SobeController c = prikazi("/view/sobe-pregled.fxml", navSobe);
        c.setNaOtvoriSobu(this::prikaziSobu);
    }

    private void prikaziSobu(Long sobaId) {
        SobaDetaljiController c = prikazi("/view/soba-detalji.fxml", navSobe);
        c.setNaNazad(this::prikaziSobe);
        c.prikazi(sobaId);
    }

    /** FR-18: obavijest "neplaćen prethodni mjesec" pri otvaranju glavnog prozora (N-04). */
    private void provjeriNeplaceneUplate() {
        try {
            appContext.uplataService().provjeriNeplacenPrethodniMjesec();
        } catch (RuntimeException e) {
            statusLabel.setText("Provjera neplaćenih uplata nije uspjela: " + e.getMessage());
        }
    }

    private void prikaziStudente() {
        prikaziStudente(null);
    }

    /** Lista studenata, po želji s filterom iz obavijesti na dashboardu. */
    private void prikaziStudente(BrziFilter filter) {
        StudentiController c = prikazi("/view/studenti.fxml", navStudenti);
        c.setOnOtvori(this::prikaziStudenta);
        if (filter != null) {
            c.primijeniBrziFilter(filter);
        }
    }

    private void prikaziDashboard() {
        DashboardController c = prikazi(DASHBOARD, navDashboard);
        c.setNaSobe(this::prikaziSobe);
        c.setNaUplate(this::onUplate);
        c.setNaListuCekanja(this::prikaziListuCekanja);
        c.setNaBackup(this::onBackup);
        c.setNaStudente(this::prikaziStudente);
        c.setNaOtvoriStudenta(id -> {
            // Kartica otvorena s dashboarda vraća se na dashboard.
            StudentFormaController k = prikazi("/view/student-forma.fxml", navDashboard);
            k.setOnNazad("Dashboard", this::prikaziDashboard);
            k.otvori(id);
        });
    }

    /**
     * FR-18: NOT pravila za studente (lista čekanja, boravak, foto, uvjerenja) poslije svake promjene ekrana,
     * u pozadini. Pravilo objavi samo novu poruku, pa ovo ne pravi toast na svaki klik.
     */
    private void provjeriPravilaStudenata() {
        Thread nit = new Thread(() -> {
            try {
                appContext.notifikacijaPravilaStudenata().provjeri();
            } catch (RuntimeException e) {
                log.warn("Provjera NOT pravila za studente nije uspjela", e);
            }
        }, "not-pravila-studenti");
        nit.setDaemon(true);
        nit.start();
    }

    private void prikaziStudenta(Long studentId) {
        StudentFormaController c = prikazi("/view/student-forma.fxml", navStudenti);
        c.setOnNazad(this::prikaziStudente);
        c.otvori(studentId);
    }

    private void prikaziListuCekanja() {
        ListaCekanjaController c = prikazi("/view/lista-cekanja.fxml", navListaCekanja);
        c.setNaOtvoriStudenta(id -> {
            // Kartica otvorena s liste čekanja vraća se na listu, ne na studente.
            StudentFormaController k = prikazi("/view/student-forma.fxml", navListaCekanja);
            k.setOnNazad("Lista čekanja", this::prikaziListuCekanja);
            k.otvori(id);
        });
    }

    private void poveziEkrane() {
        ekrani.put(navDashboard, this::prikaziDashboard);
        ekrani.put(navStudenti, this::prikaziStudente);
        ekrani.put(navCustomUpiti, this::onCustomUpiti);
        ekrani.put(navUvozExcel, this::onUvozExcel);
        ekrani.put(navListaCekanja, this::prikaziListuCekanja);
        ekrani.put(navSobe, this::prikaziSobe);
        ekrani.put(navUplate, this::onUplate);
        ekrani.put(navPrenos, this::onPrenos);
        ekrani.put(navIzvjestaji, this::onIzvjestaji);
        ekrani.put(navGodine, this::onGodine);
        ekrani.put(navKorisnici, this::onKorisnici);
        ekrani.put(navBackup, this::onBackup);
        ekrani.put(navHistorija, this::onHistorija);
        ekrani.put(navPostavke, this::onPostavke);
    }

    /**
     * N-01: aktivna AG promijenjena u headeru. Osvježi header i ponovo otvori trenutni ekran, da radi s novom AG.
     * Kartica studenta se pri tome vraća na listu svog menija.
     */
    private void aktivnaGodinaPromijenjena() {
        osvjeziGodinu();
        provjeriNeplaceneUplate();
        Runnable ekran = aktivanNav == null ? null : ekrani.get(aktivanNav);
        if (ekran != null) {
            ekran.run();
        }
    }

    private <T> T prikazi(String fxml, Button nav) {
        FXMLLoader loader = new FXMLLoader(getClass().getResource(fxml));
        loader.setControllerFactory(appContext.controllerFactory());
        Parent ekran;
        try {
            ekran = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Ne mogu učitati ekran " + fxml, e);
        }
        sadrzaj.getChildren().setAll(ekran);
        if (!DASHBOARD.equals(fxml)) {
            provjeriPravilaStudenata();
        }
        for (Button stavka : List.of(navDashboard, navStudenti, navCustomUpiti, navUvozExcel, navListaCekanja, navSobe, navUplate, navPrenos, navIzvjestaji,
                navGodine, navKorisnici, navBackup, navHistorija, navPostavke)) {
            stavka.getStyleClass().remove("nav-aktivan");
        }
        nav.getStyleClass().add("nav-aktivan");
        aktivanNav = nav;
        return loader.getController();
    }

    private void osvjeziUstanovu() {
        lblUstanova.setText(appContext.postavkeService().nazivUstanove());
    }

    private void osvjeziZvonce() {
        int broj = appContext.notifikacijaService().brojNeprocitanih();
        btnObavijesti.setText(broj == 0 ? "Obavijesti" : "Obavijesti (" + broj + ")");
    }

    private void toast(String tekst) {
        lblToast.setText(tekst);
        lblToast.setVisible(true);
        lblToast.setManaged(true);
        if (toastSakrivanje != null) {
            toastSakrivanje.stop();
        }
        toastSakrivanje = new PauseTransition(Duration.seconds(4));
        toastSakrivanje.setOnFinished(e -> {
            lblToast.setVisible(false);
            lblToast.setManaged(false);
        });
        toastSakrivanje.play();
    }

    /** Aktivna AG za globalnu pretragu i izbor u headeru; zove se i poslije promjene na ekranu godina. */
    private void osvjeziGodinu() {
        try {
            aktivnaGodinaId = appContext.akademskaGodinaService().getAktivna().getId();
        } catch (PoslovnoPraviloException e) {
            aktivnaGodinaId = null;
        }
        izborGodine.osvjezi();
    }

    private String probeDatabase() {
        try (Connection connection = appContext.database().getConnection();
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT DATABASE()")) {
            String db = rs.next() ? rs.getString(1) : null;
            return "Baza povezana: " + (db == null ? "(nema)" : db);
        } catch (Exception ex) {
            return "Baza nije dostupna: " + ex.getMessage();
        }
    }
}
