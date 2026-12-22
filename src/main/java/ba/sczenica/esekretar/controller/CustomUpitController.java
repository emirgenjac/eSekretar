package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Kanton;
import ba.sczenica.esekretar.model.UpitSablon;
import ba.sczenica.esekretar.query.DefinicijaUpita;
import ba.sczenica.esekretar.query.FilterUpita;
import ba.sczenica.esekretar.query.KolonaUpita;
import ba.sczenica.esekretar.query.OperatorUpita;
import ba.sczenica.esekretar.query.RezultatUpita;
import ba.sczenica.esekretar.report.FormatIzvoza;
import ba.sczenica.esekretar.service.CustomUpitService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.PostavkeService;
import ba.sczenica.esekretar.service.ValidacijaException;
import ba.sczenica.esekretar.ui.AlertUtil;
import java.util.ArrayList;
import java.util.List;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

/** Ekran custom upita (FR-16, D-04 mockup 03). Aktivan je uvijek tekuća akademska godina. */
public class CustomUpitController {

    private final CustomUpitService upiti;
    private final AppContext app;
    private final List<ToggleButton> koloneDugmad = new ArrayList<>();
    private final List<FilterRed> redovi = new ArrayList<>();
    private List<String> kantoni = List.of();
    private RezultatUpita rezultat;
    private String nazivGodine = "";

    @FXML
    private Label lblGodina;
    @FXML
    private ScrollPane gornjiDio;
    @FXML
    private VBox izborUpita;
    @FXML
    private FlowPane kolone;
    @FXML
    private VBox filteri;
    @FXML
    private TextField txtNaziv;
    @FXML
    private ComboBox<UpitSablon> cbSablon;
    @FXML
    private TableView<List<Object>> tabela;
    @FXML
    private Label lblBroj;
    @FXML
    private Button btnPdf;
    @FXML
    private Button btnExcel;

    public CustomUpitController(AppContext app) {
        this.app = app;
        this.upiti = app.customUpitService();
    }

    @FXML
    private void initialize() {
        for (KolonaUpita kolona : KolonaUpita.values()) {
            ToggleButton dugme = new ToggleButton(kolona.labela());
            dugme.setUserData(kolona);
            dugme.getStyleClass().add("kolona-cvor");
            dugme.setSelected(KolonaUpita.podrazumijevane().contains(kolona));
            kolone.getChildren().add(dugme);
            koloneDugmad.add(dugme);
        }
        // Dio s kolonama i filterima traži onoliko visine koliko mu stvarno treba za trenutnu širinu;
        // kad nema mjesta, skrola se, a ostatak prostora dobija tabela rezultata.
        gornjiDio.prefViewportHeightProperty().bind(izborUpita.heightProperty());
        osvjeziGodinu();
        osvjeziSablone(null);
    }

    @FXML
    private void onDodajFilter() {
        dodajFilter(null);
    }

    @FXML
    private void onPokreni() {
        try {
            AkademskaGodina godina = app.akademskaGodinaService().getAktivna();
            nazivGodine = godina.getNaziv();
            lblGodina.setText(nazivGodine);
            rezultat = upiti.pokreni(definicija(), godina.getId());
            prikazi(rezultat);
        } catch (ValidacijaException | PoslovnoPraviloException e) {
            AlertUtil.warn("Custom upit", e.getMessage());
        }
    }

    @FXML
    private void onSacuvaj() {
        try {
            UpitSablon sacuvan = upiti.sacuvaj(txtNaziv.getText(), definicija());
            txtNaziv.setText(sacuvan.naziv());
            osvjeziSablone(sacuvan.id());
            AlertUtil.info("Custom upit", "Šablon je sačuvan.");
        } catch (ValidacijaException e) {
            AlertUtil.warn("Custom upit", e.getMessage());
        }
    }

    @FXML
    private void onUcitaj() {
        UpitSablon sablon = cbSablon.getValue();
        if (sablon == null) {
            AlertUtil.warn("Custom upit", "Izaberite šablon.");
            return;
        }
        try {
            primijeni(upiti.ucitaj(sablon.id()));
            txtNaziv.setText(sablon.naziv());
        } catch (ValidacijaException e) {
            AlertUtil.warn("Custom upit", e.getMessage());
        }
    }

    @FXML
    private void onObrisi() {
        UpitSablon sablon = cbSablon.getValue();
        if (sablon == null) {
            AlertUtil.warn("Custom upit", "Izaberite šablon.");
            return;
        }
        if (!AlertUtil.confirm("Custom upit", "Obrisati šablon „" + sablon.naziv() + "“?")) {
            return;
        }
        try {
            upiti.obrisi(sablon.id());
            osvjeziSablone(null);
        } catch (ValidacijaException e) {
            AlertUtil.warn("Custom upit", e.getMessage());
        }
    }

    @FXML
    private void onPdf() {
        izvezi(FormatIzvoza.PDF);
    }

    @FXML
    private void onExcel() {
        izvezi(FormatIzvoza.XLSX);
    }

    private void izvezi(FormatIzvoza format) {
        PostavkeService.PostavkeEkran postavke = app.postavkeService().ucitaj();
        IzvozFajla.izvezi(tabela.getScene().getWindow(), app.izvjestajService(), format,
                () -> upiti.zaIzvoz(rezultat, app.postavkeService().nazivUstanove(), postavke.adresa(), nazivGodine),
                List.of(btnPdf, btnExcel));
    }

    private void prikazi(RezultatUpita r) {
        tabela.getColumns().clear();
        tabela.getItems().clear();
        Text mjera = new Text();
        mjera.setFont(Font.getDefault());
        for (int i = 0; i < r.kolone().size(); i++) {
            int indeks = i;
            KolonaUpita kolona = r.kolone().get(i);
            TableColumn<List<Object>, String> c = new TableColumn<>(kolona.labela());
            c.setCellValueFactory(d -> new SimpleStringProperty(kolona.prikaz(vrijednost(d.getValue(), indeks))));
            c.setPrefWidth(sirinaKolone(mjera, kolona, indeks, r.redovi()));
            tabela.getColumns().add(c);
        }
        tabela.getItems().setAll(r.redovi());
        lblBroj.setText("Redova: " + r.redovi().size());
        boolean izvoz = r.kolone().size() >= 2;
        btnPdf.setDisable(!izvoz);
        btnExcel.setDisable(!izvoz);
    }

    /** Širina naslova ili najdužeg prikazanog unosa, plus razmak ćelije i strelice sortiranja. */
    private static double sirinaKolone(Text mjera, KolonaUpita kolona, int indeks, List<List<Object>> redovi) {
        double najduze = sirinaTeksta(mjera, kolona.labela());
        for (List<Object> red : redovi) {
            najduze = Math.max(najduze, sirinaTeksta(mjera, kolona.prikaz(vrijednost(red, indeks))));
        }
        return najduze + 28;
    }

    private static double sirinaTeksta(Text mjera, String tekst) {
        mjera.setText(tekst == null ? "" : tekst);
        return mjera.getLayoutBounds().getWidth();
    }

    private static Object vrijednost(List<Object> red, int indeks) {
        return red != null && indeks < red.size() ? red.get(indeks) : null;
    }

    private DefinicijaUpita definicija() {
        List<KolonaUpita> izabrane = new ArrayList<>();
        for (ToggleButton dugme : koloneDugmad) {
            if (dugme.isSelected()) {
                izabrane.add((KolonaUpita) dugme.getUserData());
            }
        }
        List<FilterUpita> uslovi = new ArrayList<>();
        for (FilterRed red : redovi) {
            uslovi.add(red.procitaj());
        }
        return new DefinicijaUpita(izabrane, uslovi);
    }

    private void primijeni(DefinicijaUpita definicija) {
        for (ToggleButton dugme : koloneDugmad) {
            dugme.setSelected(definicija.kolone().contains(dugme.getUserData()));
        }
        filteri.getChildren().clear();
        redovi.clear();
        for (FilterUpita filter : definicija.filteri()) {
            dodajFilter(filter);
        }
        rezultat = null;
        btnPdf.setDisable(true);
        btnExcel.setDisable(true);
        lblBroj.setText("");
    }

    private void dodajFilter(FilterUpita postojeci) {
        FilterRed red = new FilterRed(postojeci);
        redovi.add(red);
        filteri.getChildren().add(red.box);
    }

    private void osvjeziGodinu() {
        try {
            AkademskaGodina godina = app.akademskaGodinaService().getAktivna();
            nazivGodine = godina.getNaziv();
            lblGodina.setText(nazivGodine);
        } catch (PoslovnoPraviloException e) {
            lblGodina.setText("Nema aktivne godine");
        }
    }

    private void osvjeziSablone(Long izabraniId) {
        List<UpitSablon> lista = upiti.sabloni();
        cbSablon.getItems().setAll(lista);
        if (izabraniId != null) {
            lista.stream().filter(s -> s.id() == izabraniId).findFirst().ifPresent(cbSablon::setValue);
        }
    }

    private List<String> kantoni() {
        if (kantoni.isEmpty()) {
            kantoni = app.studentService().getKantoni().stream().map(Kanton::getNaziv).toList();
        }
        return kantoni;
    }

    private final class FilterRed {
        private final HBox box = new HBox(8);
        private final ComboBox<KolonaUpita> cbKolona = new ComboBox<>();
        private final ComboBox<OperatorUpita> cbOperator = new ComboBox<>();
        private final TextField txt = new TextField();
        private final TextField txtDo = new TextField();
        private final ComboBox<Izbor> cbIzbor = new ComboBox<>();

        private FilterRed(FilterUpita postojeci) {
            cbKolona.getItems().addAll(java.util.Arrays.stream(KolonaUpita.values()).filter(KolonaUpita::filter).toList());
            cbKolona.setPrefWidth(190);
            cbOperator.setPrefWidth(120);
            txt.setPromptText("Vrijednost");
            txtDo.setPromptText("do");
            txtDo.setPrefWidth(120);
            cbIzbor.setPrefWidth(180);
            HBox.setHgrow(txt, Priority.ALWAYS);
            Button ukloni = new Button("Ukloni");
            ukloni.setOnAction(e -> {
                filteri.getChildren().remove(box);
                redovi.remove(this);
            });
            Region razmak = new Region();
            HBox.setHgrow(razmak, Priority.ALWAYS);
            box.getChildren().addAll(cbKolona, cbOperator, txt, txtDo, cbIzbor, razmak, ukloni);
            cbKolona.setOnAction(e -> osvjeziOperatore());
            cbOperator.setOnAction(e -> osvjeziUnos());
            if (postojeci != null) {
                cbKolona.setValue(postojeci.kolona());
                osvjeziOperatore();
                cbOperator.setValue(postojeci.operator());
                osvjeziUnos();
                if (postojeci.operator() == OperatorUpita.JEDNO_OD) {
                    txt.setText(String.join(", ", postojeci.vrijednosti()));
                } else {
                    txt.setText(postojeci.vrijednost() == null ? "" : postojeci.vrijednost());
                    txtDo.setText(postojeci.vrijednostDo() == null ? "" : postojeci.vrijednostDo());
                    odaberiIzbor(postojeci.vrijednost());
                }
            } else {
                cbKolona.getSelectionModel().selectFirst();
                osvjeziOperatore();
            }
        }

        private void osvjeziOperatore() {
            KolonaUpita kolona = cbKolona.getValue();
            OperatorUpita trenutni = cbOperator.getValue();
            cbOperator.getItems().setAll(java.util.Arrays.stream(OperatorUpita.values())
                    .filter(op -> kolona != null && op.dozvoljenZa(kolona.tip())).toList());
            if (trenutni != null && cbOperator.getItems().contains(trenutni)) {
                cbOperator.setValue(trenutni);
            } else {
                cbOperator.getSelectionModel().selectFirst();
            }
            osvjeziUnos();
        }

        private void osvjeziUnos() {
            OperatorUpita operator = cbOperator.getValue();
            KolonaUpita kolona = cbKolona.getValue();
            boolean prazno = operator == null || operator.bezVrijednosti();
            boolean izmedju = operator != null && operator.traziDvijeVrijednosti();
            boolean lista = operator != null && operator.traziListu();
            boolean izbor = !prazno && !lista && kolona != null && kolona.tip() == ba.sczenica.esekretar.query.TipPolja.IZBOR
                    && (!kolona.dozvoljene().isEmpty() || kolona == KolonaUpita.KANTON);
            boolean daNe = !prazno && !lista && kolona != null
                    && kolona.tip() == ba.sczenica.esekretar.query.TipPolja.DA_NE;
            txt.setVisible(!prazno && !izbor && !daNe);
            txt.setManaged(txt.isVisible());
            txtDo.setVisible(izmedju);
            txtDo.setManaged(izmedju);
            cbIzbor.setVisible(izbor || daNe);
            cbIzbor.setManaged(cbIzbor.isVisible());
            if (lista) {
                txt.setPromptText("Vrijednosti odvojene zarezom");
            } else if (kolona != null && kolona.tip() == ba.sczenica.esekretar.query.TipPolja.DATUM) {
                txt.setPromptText("dd.MM.yyyy");
            } else {
                txt.setPromptText("Vrijednost");
            }
            if (daNe) {
                cbIzbor.getItems().setAll(new Izbor("da", "Da"), new Izbor("ne", "Ne"));
            } else if (izbor && kolona == KolonaUpita.KANTON) {
                cbIzbor.getItems().setAll(kantoni().stream().map(k -> new Izbor(k, k)).toList());
            } else if (izbor) {
                cbIzbor.getItems().setAll(kolona.dozvoljene().stream().map(v -> new Izbor(v, kolona.prikaz(v))).toList());
            }
        }

        private void odaberiIzbor(String vrijednost) {
            if (vrijednost == null) {
                return;
            }
            cbIzbor.getItems().stream().filter(i -> i.vrijednost.equals(vrijednost)).findFirst()
                    .ifPresent(cbIzbor::setValue);
        }

        private FilterUpita procitaj() {
            KolonaUpita kolona = cbKolona.getValue();
            OperatorUpita operator = cbOperator.getValue();
            if (kolona == null || operator == null) {
                throw new ValidacijaException("Filter nije potpun.");
            }
            if (operator == OperatorUpita.PRAZNO) {
                return FilterUpita.prazno(kolona);
            }
            if (operator == OperatorUpita.IZMEDJU) {
                return FilterUpita.izmedju(kolona, txt.getText(), txtDo.getText());
            }
            if (operator == OperatorUpita.JEDNO_OD) {
                List<String> vrijednosti = java.util.Arrays.stream(txt.getText().split(","))
                        .map(String::strip).filter(s -> !s.isEmpty()).toList();
                return FilterUpita.jednoOd(kolona, vrijednosti);
            }
            String vrijednost = cbIzbor.isVisible() && cbIzbor.getValue() != null
                    ? cbIzbor.getValue().vrijednost : txt.getText();
            return FilterUpita.jedan(kolona, operator, vrijednost);
        }
    }

    private record Izbor(String vrijednost, String labela) {
        @Override
        public String toString() {
            return labela;
        }
    }
}
