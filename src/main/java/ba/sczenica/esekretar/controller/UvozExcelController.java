package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.excel.ExcelRed;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.report.FormatIzvoza;
import ba.sczenica.esekretar.service.ExcelUvozService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.ValidacijaException;
import ba.sczenica.esekretar.ui.AlertUtil;
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.FileChooser;

/** Uvoz Excela i izvoz „Pregled kao Excel“ (FR-21, mockup 04). */
public class UvozExcelController {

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
    private TableColumn<ExcelRed, String> colRed;
    @FXML
    private TableColumn<ExcelRed, String> colPrezime;
    @FXML
    private TableColumn<ExcelRed, String> colIme;
    @FXML
    private TableColumn<ExcelRed, String> colJmbg;
    @FXML
    private TableColumn<ExcelRed, String> colFakultet;
    @FXML
    private TableColumn<ExcelRed, String> colSoba;
    @FXML
    private TableColumn<ExcelRed, String> colStatus;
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
        colRed.setCellValueFactory(c -> new SimpleStringProperty(Integer.toString(c.getValue().brojReda())));
        colPrezime.setCellValueFactory(c -> tekst(c.getValue().prezime()));
        colIme.setCellValueFactory(c -> tekst(c.getValue().ime()));
        colJmbg.setCellValueFactory(c -> tekst(c.getValue().jmbg()));
        colFakultet.setCellValueFactory(c -> tekst(c.getValue().fakultet()));
        colSoba.setCellValueFactory(c -> tekst(c.getValue().soba()));
        colStatus.setCellValueFactory(c -> tekst(c.getValue().status()));
        osvjeziSazetak();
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
        } catch (ValidacijaException | PoslovnoPraviloException e) {
            AlertUtil.warn("Uvoz Excel", e.getMessage());
        }
    }

    @FXML
    private void onUvezi() {
        AkademskaGodina godina = cbGodina.getValue();
        long ispravnih = redovi.stream().filter(ExcelRed::ispravan).count();
        if (godina == null || ispravnih == 0) {
            AlertUtil.warn("Uvoz Excel", "Nema ispravnih redova za uvoz.");
            return;
        }
        if (!AlertUtil.confirm("Uvoz Excel",
                "Uvesti " + ispravnih + " ispravnih redova u " + godina.getNaziv() + "?")) {
            return;
        }
        try {
            int broj = uvoz.uvezi(godina, redovi);
            AlertUtil.info("Uvoz Excel", "Uvezeno redova: " + broj + ".");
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
        IzvozFajla.snimi(tabela.getScene().getWindow(), FormatIzvoza.XLSX, "greske-uvoza",
                putanja -> uvoz.izveziGreske(redovi, putanja), "Izvještaj grešaka je snimljen", List.of(btnGreske));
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
        btnUvezi.setDisable(redovi.stream().noneMatch(ExcelRed::ispravan));
        btnGreske.setDisable(greske == 0);
    }

    private static SimpleStringProperty tekst(String vrijednost) {
        return new SimpleStringProperty(vrijednost == null ? "" : vrijednost);
    }
}
