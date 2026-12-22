package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.model.BackupFajl;
import ba.sczenica.esekretar.model.VrstaBackupa;
import ba.sczenica.esekretar.service.BackupException;
import ba.sczenica.esekretar.service.BackupService;
import ba.sczenica.esekretar.service.ExcelBackupIzvoz;
import ba.sczenica.esekretar.service.OdjavaKorisnika;
import ba.sczenica.esekretar.ui.AlertUtil;
import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.awt.Desktop;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Ekran Backup / restore (mockupi D06-10 i D06-11). Sve operacije idu kroz
 * {@link BackupService} u pozadinskom Task-u; Controller ne zove DAO.
 */
public class BackupController {

    private static final DateTimeFormatter PRIKAZ = DateTimeFormatter.ofPattern("dd.MM.yyyy. HH:mm");

    @FXML private Label posljednjiLabel;
    @FXML private Label posljednjiStatusLabel;
    @FXML private Label sljedeciLabel;
    @FXML private Label intervalLabel;
    @FXML private TableView<BackupFajl> tabela;
    @FXML private TableColumn<BackupFajl, String> fajlKolona;
    @FXML private TableColumn<BackupFajl, String> kreiranKolona;
    @FXML private TableColumn<BackupFajl, String> vrstaKolona;
    @FXML private TableColumn<BackupFajl, String> velicinaKolona;
    @FXML private Button napraviButton;
    @FXML private Button excelButton;
    @FXML private Button otvoriFolderButton;
    @FXML private Button vratiButton;
    @FXML private ProgressIndicator napredak;
    @FXML private Label porukaLabel;
    @FXML private Label upozorenjeLabel;

    private BackupService backupService;
    private ExcelBackupIzvoz excelIzvoz;
    private OdjavaKorisnika odjava;
    private Runnable poslijeBackupa = () -> { };
    private Runnable poslijeVracanja = () -> { };

    /**
     * Postavlja zavisnosti nakon učitavanja FXML-a.
     * {@code excelIzvoz} može biti {@code null} dok E-06 nije gotov; dugme je tada isključeno.
     */
    public void postavi(BackupService backupService, ExcelBackupIzvoz excelIzvoz, OdjavaKorisnika odjava) {
        postavi(backupService, excelIzvoz, odjava, () -> { }, () -> { });
    }

    /**
     * Kao gore; {@code poslijeBackupa} se pozove u pozadini poslije uspješnog ručnog backupa, da se
     * upozorenje o starom backupu odmah skloni, a {@code poslijeVracanja} poslije uspješnog vraćanja
     * baze, da se obavijesti usklade s vraćenom bazom (BUGOVI.md 26).
     */
    public void postavi(BackupService backupService, ExcelBackupIzvoz excelIzvoz, OdjavaKorisnika odjava,
                        Runnable poslijeBackupa, Runnable poslijeVracanja) {
        this.poslijeBackupa = poslijeBackupa == null ? () -> { } : poslijeBackupa;
        this.poslijeVracanja = poslijeVracanja == null ? () -> { } : poslijeVracanja;
        this.backupService = backupService;
        this.excelIzvoz = excelIzvoz;
        this.odjava = odjava;
        excelButton.setDisable(excelIzvoz == null);
        osvjezi();
    }

    @FXML
    private void initialize() {
        fajlKolona.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().imeFajla()));
        kreiranKolona.setCellValueFactory(c -> new SimpleStringProperty(PRIKAZ.format(c.getValue().kreiran())));
        vrstaKolona.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().vrsta().opis()));
        velicinaKolona.setCellValueFactory(c -> new SimpleStringProperty(velicina(c.getValue().velicina())));
        vratiButton.disableProperty().bind(Bindings.or(
                tabela.getSelectionModel().selectedItemProperty().isNull(), napredak.visibleProperty()));
        napraviButton.disableProperty().bind(napredak.visibleProperty());
        napredak.setVisible(false);
        upozorenjeLabel.managedProperty().bind(upozorenjeLabel.visibleProperty());
        upozorenjeLabel.setVisible(false);
    }

    @FXML
    private void onNapraviBackup() {
        pokreni("Pravim backup…", () -> {
            BackupFajl b = backupService.napraviBackup(VrstaBackupa.RUCNI);
            poslijeBackupa.run();
            return b;
        }, b -> poruka("Backup napravljen: " + b.imeFajla()));
    }

    @FXML
    private void onExcelBackup() {
        FileChooser izbor = new FileChooser();
        izbor.setTitle("Excel backup");
        izbor.setInitialFileName("esekretar_" + LocalDate.now() + ".xlsx");
        izbor.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel (*.xlsx)", "*.xlsx"));
        File fajl = izbor.showSaveDialog(prozor());
        if (fajl == null) {
            return;
        }
        pokreni("Izvozim Excel…", () -> {
            excelIzvoz.izvezi(fajl.toPath());
            return fajl;
        }, f -> poruka("Excel backup spremljen: " + f.getName()));
    }

    @FXML
    private void onOtvoriFolder() {
        pokreni(null, () -> {
            Path folder = backupService.folderBackupa();
            Files.createDirectories(folder);
            if (!Desktop.isDesktopSupported()) {
                throw new BackupException("Otvaranje foldera nije podržano na ovom računaru: " + folder);
            }
            Desktop.getDesktop().open(folder.toFile());
            return folder;
        }, f -> { });
    }

    @FXML
    private void onVrati() {
        BackupFajl odabrani = tabela.getSelectionModel().getSelectedItem();
        if (odabrani == null || !prvaPotvrda(odabrani)) {
            return;
        }
        Optional<String> potvrda = drugaPotvrda(odabrani);
        if (potvrda.isEmpty()) {
            return;
        }
        pokreni("Vraćam bazu…", () -> {
            BackupFajl b = backupService.vratiBackup(odabrani, potvrda.get());
            poslijeVracanja.run();
            return b;
        }, sigurnosni -> {
            Alert info = AlertUtil.alert(Alert.AlertType.INFORMATION,
                    "Baza je vraćena na stanje iz " + odabrani.imeFajla() + ".\n"
                            + "Stanje prije vraćanja je sačuvano u " + sigurnosni.imeFajla() + ".\n"
                            + "Potrebna je ponovna prijava.");
            info.setHeaderText("Vraćanje završeno");
            info.initOwner(prozor());
            info.showAndWait();
            odjava.odjaviIPonovoPrijavi();
        });
    }

    private boolean prvaPotvrda(BackupFajl b) {
        Alert a = AlertUtil.alert(Alert.AlertType.CONFIRMATION, null);
        a.initOwner(prozor());
        a.setTitle("Vraćanje baze");
        a.setHeaderText("Vraćanje baze — korak 1 od 2");
        a.setContentText("Želite li vratiti bazu na stanje iz " + b.imeFajla()
                + " (" + PRIKAZ.format(b.kreiran()) + ")?");
        return a.showAndWait().filter(AlertUtil.U_REDU::equals).isPresent();
    }

    private Optional<String> drugaPotvrda(BackupFajl b) {
        Dialog<String> d = new Dialog<>();
        d.initOwner(prozor());
        d.setTitle("Vraćanje baze");
        d.setHeaderText("Vraćanje baze — korak 2 od 2");
        ButtonType vrati = new ButtonType("Vrati bazu", ButtonBar.ButtonData.OK_DONE);
        ButtonType otkazi = new ButtonType("Otkaži", ButtonBar.ButtonData.CANCEL_CLOSE);
        d.getDialogPane().getButtonTypes().addAll(otkazi, vrati);

        TextField unos = new TextField();
        unos.setPromptText(BackupService.RIJEC_POTVRDE);
        Label upozorenje = new Label("Sve trenutne podatke zamijenit će stanje iz " + b.imeFajla()
                + " (" + PRIKAZ.format(b.kreiran()) + "). Promjene nakon tog trenutka bit će izgubljene.");
        upozorenje.setWrapText(true);
        Label napomena = new Label("Prije vraćanja automatski se pravi sigurnosni backup trenutnog stanja. "
                + "Nakon vraćanja traži se ponovna prijava.");
        napomena.setWrapText(true);
        VBox sadrzaj = new VBox(10, upozorenje, napomena, new Label("Upišite " + BackupService.RIJEC_POTVRDE), unos);
        sadrzaj.setPrefWidth(420);
        d.getDialogPane().setContent(sadrzaj);

        Button vratiDugme = (Button) d.getDialogPane().lookupButton(vrati);
        vratiDugme.getStyleClass().add("danger");
        vratiDugme.disableProperty().bind(Bindings.createBooleanBinding(
                () -> !BackupService.RIJEC_POTVRDE.equals(unos.getText().strip()), unos.textProperty()));
        d.setResultConverter(dugme -> dugme == vrati ? unos.getText() : null);
        d.setOnShown(e -> unos.requestFocus());
        return d.showAndWait();
    }

    private void osvjezi() {
        Task<Stanje> t = new Task<>() {
            @Override
            protected Stanje call() throws Exception {
                return new Stanje(backupService.listaBackupa(), backupService.sljedeciAutomatski().orElse(null),
                        backupService.intervalDana());
            }
        };
        t.setOnSucceeded(e -> prikazi(t.getValue()));
        t.setOnFailed(e -> {
            if (t.getException() instanceof IllegalStateException nepodeseno) {
                prikaziNepodeseno(nepodeseno.getMessage());
            } else {
                greska(t.getException());
            }
        });
        pokreniNit(t);
    }

    /**
     * Backup još nije podešen u Postavkama (npr. svježa instalacija): poruka ostaje na ekranu
     * umjesto prozora s greškom pri svakom otvaranju.
     */
    private void prikaziNepodeseno(String razlog) {
        upozorenjeLabel.setText("Backup još nije podešen. " + razlog
                + " Tamo unesite i putanju do mysqldump.");
        upozorenjeLabel.setVisible(true);
        tabela.getItems().clear();
        posljednjiLabel.setText("—");
        posljednjiStatusLabel.setText("backup nije podešen");
        sljedeciLabel.setText("—");
        intervalLabel.setText("—");
    }

    private void prikazi(Stanje s) {
        upozorenjeLabel.setVisible(false);
        tabela.getItems().setAll(s.backupi());
        if (s.backupi().isEmpty()) {
            posljednjiLabel.setText("—");
            posljednjiStatusLabel.setText("još nema backupa");
        } else {
            posljednjiLabel.setText(PRIKAZ.format(s.backupi().get(0).kreiran()));
            posljednjiStatusLabel.setText("uspješno");
        }
        sljedeciLabel.setText(s.sljedeci() == null ? "pri sljedećoj provjeri" : PRIKAZ.format(s.sljedeci()));
        intervalLabel.setText("svakih " + s.intervalDana() + " dana");
    }

    /** Pokreće posao u pozadini, prikazuje napredak i osvježava listu nakon uspjeha. */
    private <T> void pokreni(String opis, Posao<T> posao, Consumer<T> uspjeh) {
        Task<T> t = new Task<>() {
            @Override
            protected T call() throws Exception {
                return posao.izvrsi();
            }
        };
        if (opis != null) {
            napredak.setVisible(true);
            poruka(opis);
        }
        t.setOnSucceeded(e -> {
            napredak.setVisible(false);
            uspjeh.accept(t.getValue());
            osvjezi();
        });
        t.setOnFailed(e -> {
            napredak.setVisible(false);
            greska(t.getException());
            osvjezi();
        });
        pokreniNit(t);
    }

    private void greska(Throwable e) {
        poruka("");
        Alert a = AlertUtil.alert(Alert.AlertType.ERROR, e == null ? "Nepoznata greška" : e.getMessage());
        a.setTitle("Greška");
        a.setHeaderText("Backup / restore");
        a.initOwner(prozor());
        a.show();
    }

    private void poruka(String tekst) {
        porukaLabel.setText(tekst);
    }

    private Window prozor() {
        return tabela.getScene() == null ? null : tabela.getScene().getWindow();
    }

    private static void pokreniNit(Task<?> t) {
        Thread nit = new Thread(t, "backup-ekran");
        nit.setDaemon(true);
        nit.start();
    }

    static String velicina(long bajtova) {
        if (bajtova < 1024) {
            return bajtova + " B";
        }
        if (bajtova < 1024L * 1024) {
            return String.format(Locale.forLanguageTag("bs"), "%.1f KB", bajtova / 1024.0);
        }
        return String.format(Locale.forLanguageTag("bs"), "%.1f MB", bajtova / (1024.0 * 1024));
    }

    @FunctionalInterface
    private interface Posao<T> {
        T izvrsi() throws Exception;
    }

    private record Stanje(List<BackupFajl> backupi, LocalDateTime sljedeci, int intervalDana) { }
}
