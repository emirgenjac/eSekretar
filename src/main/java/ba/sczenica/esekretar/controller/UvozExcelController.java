package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.excel.ExcelKolone;
import ba.sczenica.esekretar.excel.ExcelRed;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.report.FormatIzvoza;
import ba.sczenica.esekretar.service.ExcelUvozService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.ValidacijaException;
import ba.sczenica.esekretar.ui.AlertUtil;
import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.stage.FileChooser;

/** Uvoz Excela i izvoz „Pregled kao Excel“ (FR-21, mockup 04). */
public class UvozExcelController {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("d.M.uuuu.");

    private final ExcelUvozService uvoz;
    private final AppContext app;
    private Path fajl;
    private List<ExcelRed> redovi = List.of();

    @FXML
    private ComboBox<AkademskaGodina> cbGodina;
    @FXML
    private Label lblFajl;
    @FXML
    private Label lblSazetak;
    @FXML
    private TableView<ExcelRed> tabela;
    @FXML
    private Button btnUvezi;
    @FXML
    private Button btnGreske;

    public UvozExcelController(AppContext app) {
        this.app = app;
        this.uvoz = app.excelUvozService();
    }

    @FXML
    private void initialize() {
        cbGodina.setItems(FXCollections.observableArrayList(app.akademskaGodinaService().getSve()));
        cbGodina.getSelectionModel().select(app.akademskaGodinaService().getAktivna());
        tabela.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        List<TableColumn<ExcelRed, String>> kolone = new ArrayList<>();
        kolone.add(kolona("#", 50, r -> Integer.toString(r.brojReda())));
        kolone.add(kolona("Prezime", 130, ExcelRed::prezime));
        kolone.add(kolona("Ime roditelja", 120, ExcelRed::imeRoditelja));
        kolone.add(kolona("Ime", 110, ExcelRed::ime));
        kolone.add(kolona("Telefoni roditelja", 160, r -> String.join(", ", r.telefoniRoditelja())));
        kolone.add(kolona("Kanton", 70, ExcelRed::kanton));
        kolone.add(kolona("Općina", 110, ExcelRed::opcina));
        kolone.add(kolona("Adresa", 160, ExcelRed::adresa));
        kolone.add(kolona("Spol", 50, ExcelRed::spol));
        kolone.add(kolona("E-mail", 180, ExcelRed::email));
        kolone.add(kolona("Telefon", 110, ExcelRed::telefon));
        kolone.add(kolona("Broj ugovora", 160, ExcelRed::brojUgovora));
        kolone.add(kolona("Fakultet", 180, ExcelRed::fakultet));
        kolone.add(kolona("Godina studija", 110, ExcelRed::godinaStudija));
        kolone.add(kolona("Trajanje studija", 110, r -> broj(r.trajanjeStudija())));
        kolone.add(kolona("Godina upisa", 100, r -> broj(r.godinaUpisa())));
        kolone.add(kolona("JMBG", 130, ExcelRed::jmbg));
        kolone.add(kolona("Broj lične", 110, ExcelRed::brojLicne));
        kolone.add(kolona("Datum prijave", 110, r -> datum(r.datumPrijave())));
        kolone.add(kolona("Soba", 60, ExcelRed::soba));
        kolone.add(kolona("Datum zaduženja", 120, r -> datum(r.datumZaduzenja())));
        kolone.add(kolona("Broj kartice", 90, ExcelRed::brojKartice));
        kolone.add(kolona("Ljekarsko uvjerenje", 80, r -> da(r.ljekarsko())));
        kolone.add(kolona("Fakultetsko uvjerenje", 80, r -> da(r.fakultetsko())));
        for (int mjesec : ExcelKolone.MJESECI) {
            kolone.add(kolona(Integer.toString(mjesec), 70, r -> iznos(r, mjesec)));
        }
        kolone.add(kolona("Status", 280, ExcelRed::status));
        tabela.getColumns().setAll(kolone);
        osvjeziSazetak();
    }

    private static TableColumn<ExcelRed, String> kolona(String naslov, double sirina, Function<ExcelRed, String> vrijednost) {
        TableColumn<ExcelRed, String> kolona = new TableColumn<>(naslov);
        kolona.setPrefWidth(sirina);
        kolona.setCellValueFactory(c -> tekst(vrijednost.apply(c.getValue())));
        return kolona;
    }

    @FXML
    private void onOdaberi() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Excel evidencija");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel (.xlsx)", "*.xlsx"));
        File izabrani = chooser.showOpenDialog(tabela.getScene().getWindow());
        if (izabrani == null) {
            return;
        }
        fajl = izabrani.toPath();
        lblFajl.setText(izabrani.getName());
    }

    @FXML
    private void onUcitaj() {
        if (fajl == null) {
            AlertUtil.warn("Uvoz Excel", "Prvo odaberi .xlsx fajl.");
            return;
        }
        AkademskaGodina godina = cbGodina.getValue();
        if (godina == null) {
            AlertUtil.warn("Uvoz Excel", "Izaberi akademsku godinu.");
            return;
        }
        try {
            redovi = uvoz.ucitaj(fajl, godina);
            tabela.setItems(FXCollections.observableArrayList(redovi));
            osvjeziSazetak();
            if (redovi.stream().anyMatch(r -> !r.ispravan())) {
                prikaziGreske();
            }
        } catch (ValidacijaException | PoslovnoPraviloException e) {
            AlertUtil.warn("Uvoz Excel", e.getMessage());
        }
    }

    @FXML
    private void onUvezi() {
        AkademskaGodina godina = cbGodina.getValue();
        if (godina == null || redovi.isEmpty()) {
            AlertUtil.warn("Uvoz Excel", "Nema redova za uvoz.");
            return;
        }
        long greske = redovi.stream().filter(r -> !r.ispravan()).count();
        String pitanje = greske == 0
                ? "Uvesti " + redovi.size() + " redova u " + godina.getNaziv() + "?"
                : "Uvesti redove u " + godina.getNaziv() + "? Redova s greškom: " + greske
                + ". Studenti koji se mogu upisati ulaze, a za svaku grešku ide obavijest.";
        if (!AlertUtil.confirm("Uvoz Excel", pitanje)) {
            return;
        }
        try {
            int broj = uvoz.uvezi(godina, redovi);
            String poruka = "Uvezeno redova: " + broj + ".";
            if (greske > 0) {
                poruka += " Greške su u obavijestima.";
            }
            AlertUtil.info("Uvoz Excel", poruka);
        } catch (ValidacijaException | PoslovnoPraviloException e) {
            AlertUtil.warn("Uvoz Excel", e.getMessage());
        }
    }

    @FXML
    private void onGreske() {
        if (redovi.stream().noneMatch(r -> !r.ispravan())) {
            AlertUtil.warn("Uvoz Excel", "Nema redova s greškom.");
            return;
        }
        prikaziGreske();
    }

    /** Greške odmah u prozoru, bez snimanja .xlsx samo da se pročitaju. */
    private void prikaziGreske() {
        List<ExcelRed> lose = redovi.stream().filter(r -> !r.ispravan()).toList();
        StringBuilder tekst = new StringBuilder();
        for (ExcelRed red : lose) {
            if (!tekst.isEmpty()) {
                tekst.append("\n\n");
            }
            String ime = Student.punoIme(red.prezime(), red.imeRoditelja(), red.ime());
            tekst.append("Red ").append(red.brojReda());
            if (!ime.isBlank()) {
                tekst.append(" — ").append(ime);
            }
            tekst.append(" (").append(red.razduzeniSheet() ? "razduženi" : "aktivni").append(")\n");
            tekst.append(String.join("; ", red.greske()));
        }
        TextArea polje = new TextArea(tekst.toString());
        polje.setEditable(false);
        polje.setWrapText(true);
        polje.setPrefSize(560, 320);
        Dialog<ButtonType> prozor = new Dialog<>();
        prozor.initOwner(tabela.getScene().getWindow());
        prozor.setTitle("Greške uvoza");
        prozor.setHeaderText(lose.size() + (lose.size() == 1 ? " red ima grešku" : " redova ima grešku"));
        prozor.getDialogPane().setContent(polje);
        prozor.getDialogPane().getButtonTypes().add(new ButtonType("Zatvori", ButtonBar.ButtonData.CANCEL_CLOSE));
        prozor.showAndWait();
    }

    @FXML
    private void onPregled() {
        AkademskaGodina godina = cbGodina.getValue();
        if (godina == null) {
            AlertUtil.warn("Uvoz Excel", "Izaberi akademsku godinu.");
            return;
        }
        IzvozFajla.snimi(tabela.getScene().getWindow(), FormatIzvoza.XLSX, "pregled-" + godina.getNaziv(),
                putanja -> uvoz.izveziPregled(godina.getId(), putanja), "Pregled kao Excel je snimljen",
                List.of(btnUvezi));
    }

    @FXML
    private void onOtkazi() {
        fajl = null;
        redovi = List.of();
        lblFajl.setText("Fajl nije odabran");
        tabela.getItems().clear();
        osvjeziSazetak();
    }

    private void osvjeziSazetak() {
        long greske = redovi.stream().filter(r -> !r.ispravan()).count();
        long razduzeni = redovi.stream().filter(ExcelRed::razduzeniSheet).count();
        lblSazetak.setText("Redova: " + redovi.size()
                + "   Ispravnih: " + (redovi.size() - greske)
                + "   Grešaka: " + greske
                + "   Sheet razduženi: " + razduzeni);
        btnUvezi.setDisable(redovi.isEmpty());
        btnGreske.setDisable(greske == 0);
    }

    private static SimpleStringProperty tekst(String vrijednost) {
        return new SimpleStringProperty(vrijednost == null ? "" : vrijednost);
    }

    private static String broj(Integer vrijednost) {
        return vrijednost == null ? "" : vrijednost.toString();
    }

    private static String datum(LocalDate vrijednost) {
        return vrijednost == null ? "" : DATUM.format(vrijednost);
    }

    private static String da(boolean vrijednost) {
        return vrijednost ? "DA" : "";
    }

    private static String iznos(ExcelRed red, int mjesec) {
        BigDecimal iznos = red.uplate().get(mjesec);
        return iznos == null ? "" : iznos.toPlainString().replace('.', ',');
    }
}
