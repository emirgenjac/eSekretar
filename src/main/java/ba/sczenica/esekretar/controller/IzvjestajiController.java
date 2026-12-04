package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.NedostajuciPodaci;
import ba.sczenica.esekretar.model.ObuhvatIzvjestaja;
import ba.sczenica.esekretar.model.VrstaIzvjestaja;
import ba.sczenica.esekretar.report.FormatIzvoza;
import ba.sczenica.esekretar.report.Formatiranje;
import ba.sczenica.esekretar.report.Kolona;
import ba.sczenica.esekretar.report.TableData;
import ba.sczenica.esekretar.service.AkademskaGodinaService;
import ba.sczenica.esekretar.service.IzvjestajService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * Ekran "Izvještaji" (mockup D06-09, FR-15): izbor izvještaja, akademske godine i obuhvata, pregled u tabeli
 * i izvoz u PDF i .xlsx. Tabela na ekranu i izvezeni fajlovi prave se iz istog {@link TableData}.
 */
public class IzvjestajiController {

    private static final Map<VrstaIzvjestaja, String> NAPOMENE = Map.of(
            VrstaIzvjestaja.SMJESTENI,
            "Studenti koji su sada u domu, ili svi koji su u AG bili u domu, po prezimenu i imenu.",
            VrstaIzvjestaja.SOBE, "Sve sobe sa zauzetošću i trenutnim stanarima. Ne zavisi od akademske godine.",
            VrstaIzvjestaja.LISTA_CEKANJA, "Prijave na listi čekanja, po bodovima (najviše prvi).",
            VrstaIzvjestaja.STRANI, "Strani studenti s državom i brojem pasoša. Nisu na spisku za ministarstvo.",
            VrstaIzvjestaja.UPLATE,
            "Uplate po mjesecima X–VII, uplaćeno i dug na današnji dan (isti obračun kao ekran Uplate).",
            VrstaIzvjestaja.STATISTIKA,
            "Prijave po statusu, smješteni po spolu, kantonu i fakultetu, popunjenost soba i uplate.",
            VrstaIzvjestaja.MINISTARSTVO, "Kolone tačno po SRS §8.5, format D-07; strani studenti ne ulaze. "
                    + "Prije izvoza se provjerava da li nekome fale podaci.");

    private final IzvjestajService izvjestajService;
    private final AkademskaGodinaService godinaService;
    private Consumer<Long> naOtvoriStudenta = id -> { };
    private VrstaIzvjestaja vrsta = VrstaIzvjestaja.MINISTARSTVO;

    @FXML private FlowPane chipovi;
    @FXML private ComboBox<AkademskaGodina> godinaPolje;
    @FXML private ComboBox<ObuhvatIzvjestaja> obuhvatPolje;
    @FXML private Button prikaziBtn;
    @FXML private Button izveziPdf;
    @FXML private Button izveziExcel;
    @FXML private Label pregledNaslov;
    @FXML private TableView<TableData.Red> tabela;
    @FXML private Label napomena;

    public IzvjestajiController(AppContext appContext) {
        this(appContext.izvjestajService(), appContext.akademskaGodinaService());
    }

    public IzvjestajiController(IzvjestajService izvjestajService, AkademskaGodinaService godinaService) {
        this.izvjestajService = izvjestajService;
        this.godinaService = godinaService;
    }

    /** "Otvori studenta" iz dijaloga s podacima koji fale (glavni prozor otvara karticu studenta). */
    public void setNaOtvoriStudenta(Consumer<Long> naOtvoriStudenta) {
        this.naOtvoriStudenta = naOtvoriStudenta;
    }

    @FXML
    private void initialize() {
        ToggleGroup grupa = new ToggleGroup();
        for (VrstaIzvjestaja v : VrstaIzvjestaja.values()) {
            ToggleButton chip = new ToggleButton(v.getNaziv());
            chip.getStyleClass().add("chip");
            chip.setToggleGroup(grupa);
            chip.setUserData(v);
            chip.setSelected(v == vrsta);
            chipovi.getChildren().add(chip);
        }
        grupa.selectedToggleProperty().addListener((o, stari, novi) -> {
            if (novi == null) {
                stari.setSelected(true);
                return;
            }
            izaberi((VrstaIzvjestaja) novi.getUserData());
        });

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
        obuhvatPolje.getItems().setAll(ObuhvatIzvjestaja.values());
        obuhvatPolje.setValue(ObuhvatIzvjestaja.AKTIVNI);
        godinaPolje.valueProperty().addListener((o, a, b) -> prikazi());
        obuhvatPolje.valueProperty().addListener((o, a, b) -> prikazi());
        tabela.setRowFactory(t -> new TableRow<>() {
            @Override
            protected void updateItem(TableData.Red red, boolean prazno) {
                super.updateItem(red, prazno);
                getStyleClass().remove("izv-istaknut");
                if (!prazno && red != null && red.istaknut()) {
                    getStyleClass().add("izv-istaknut");
                }
            }
        });
        izaberi(vrsta);
    }

    /** Otvara ekran s izabranim izvještajem (npr. iz drugog dijela aplikacije). */
    public void izaberi(VrstaIzvjestaja v) {
        vrsta = v;
        chipovi.getChildren().forEach(n -> ((ToggleButton) n).setSelected(n.getUserData() == v));
        godinaPolje.setDisable(!v.zavisiOdGodine());
        obuhvatPolje.setDisable(!v.imaObuhvat());
        napomena.setText(NAPOMENE.get(v) + " Svaki izvještaj se izvozi u PDF i .xlsx; izvoz radi u pozadini.");
        prikazi();
    }

    @FXML
    private void prikazi() {
        try {
            prikaziTabelu(generisi());
        } catch (PoslovnoPraviloException e) {
            tabela.getColumns().clear();
            tabela.getItems().clear();
            tabela.setPlaceholder(new Label(e.getMessage()));
            pregledNaslov.setText("");
        }
    }

    @FXML
    private void izveziPdf() {
        izvezi(FormatIzvoza.PDF);
    }

    @FXML
    private void izveziExcel() {
        izvezi(FormatIzvoza.XLSX);
    }

    private void izvezi(FormatIzvoza format) {
        IzvozFajla.izvezi(tabela.getScene().getWindow(), izvjestajService, format, this::podaciZaIzvoz,
                List.of(prikaziBtn, izveziPdf, izveziExcel));
    }

    /** Svježi podaci za izvoz; za ministarstvo prvo provjera podataka koji fale (D-07 §6, TC-FR15-06). */
    private TableData podaciZaIzvoz() {
        if (vrsta == VrstaIzvjestaja.MINISTARSTVO) {
            List<NedostajuciPodaci> fale = izvjestajService.nedostajuciPodaciZaMinistarstvo(godinaId(),
                    obuhvatPolje.getValue());
            if (!fale.isEmpty() && !izveziSvejedno(fale)) {
                return null;
            }
        }
        TableData t = generisi();
        prikaziTabelu(t);
        return t;
    }

    private boolean izveziSvejedno(List<NedostajuciPodaci> fale) {
        ListView<NedostajuciPodaci> lista = new ListView<>();
        lista.getItems().setAll(fale);
        lista.setPrefSize(520, Math.min(260, 40 + fale.size() * 26));
        lista.setCellFactory(v -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(NedostajuciPodaci n, boolean prazno) {
                super.updateItem(n, prazno);
                setText(prazno || n == null ? null : n.opis());
            }
        });
        lista.getSelectionModel().selectFirst();
        Label objasnjenje = new Label("Kod „Izvezi svejedno“ polja koja fale ostaju prazna.");
        objasnjenje.setWrapText(true);

        ButtonType otvori = new ButtonType("Otvori studenta", ButtonBar.ButtonData.LEFT);
        ButtonType svejedno = new ButtonType("Izvezi svejedno", ButtonBar.ButtonData.OK_DONE);
        ButtonType otkazi = new ButtonType("Otkaži", ButtonBar.ButtonData.CANCEL_CLOSE);
        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(tabela.getScene().getWindow());
        d.setTitle("Spisak za ministarstvo");
        d.setHeaderText("Za " + fale.size() + " " + studenta(fale.size()) + " nedostaju podaci za ministarstvo");
        d.getDialogPane().setContent(new VBox(8, lista, objasnjenje));
        d.getDialogPane().getButtonTypes().addAll(otvori, svejedno, otkazi);
        ButtonType izbor = d.showAndWait().orElse(otkazi);
        if (izbor == otvori) {
            NedostajuciPodaci n = lista.getSelectionModel().getSelectedItem();
            naOtvoriStudenta.accept((n == null ? fale.getFirst() : n).studentId());
            return false;
        }
        return izbor == svejedno;
    }

    private TableData generisi() {
        return izvjestajService.generisi(vrsta, godinaId(), obuhvatPolje.getValue());
    }

    private Long godinaId() {
        AkademskaGodina g = godinaPolje.getValue();
        return g == null ? null : g.getId();
    }

    private void prikaziTabelu(TableData t) {
        tabela.getColumns().clear();
        List<Kolona> kolone = t.kolone();
        for (int i = 0; i < kolone.size(); i++) {
            Kolona k = kolone.get(i);
            int indeks = i;
            TableColumn<TableData.Red, String> c = new TableColumn<>(k.naslov());
            c.setSortable(false);
            c.setPrefWidth(Math.max(k.sirina() * 8, k.naslov().length() * 8.5 + 24));
            c.setCellValueFactory(r -> new ReadOnlyStringWrapper(
                    Formatiranje.tekst(r.getValue().celija(indeks), k.tip())));
            c.setStyle(switch (k.poravnanje()) {
                case LIJEVO -> "-fx-alignment: center-left;";
                case CENTAR -> "-fx-alignment: center;";
                case DESNO -> "-fx-alignment: center-right;";
            });
            tabela.getColumns().add(c);
        }
        tabela.getItems().setAll(t.redovi());
        tabela.setPlaceholder(new Label("Nema podataka za izabrani izvještaj."));
        AkademskaGodina g = godinaPolje.getValue();
        String ag = vrsta.zavisiOdGodine() && g != null ? " · AG " + g.getNaziv() : "";
        long redova = t.redovi().stream().filter(r -> !r.istaknut()).count();
        pregledNaslov.setText(("Pregled — " + (t.ustanova() == null ? "" : t.ustanova()) + ag + " · " + redova
                + " " + redova(redova)).toUpperCase(java.util.Locale.ROOT));
    }

    /** 1 red, 2 reda, 5 redova, 21 red. */
    static String redova(long n) {
        long d = n % 10;
        long s = n % 100;
        if (d == 1 && s != 11) {
            return "red";
        }
        if (d >= 2 && d <= 4 && (s < 12 || s > 14)) {
            return "reda";
        }
        return "redova";
    }

    /** "Za 1 studenta", "Za 3 studenta", "Za 5 studenata". */
    static String studenta(int n) {
        int d = n % 10;
        int s = n % 100;
        return (d >= 1 && d <= 4 && (s < 11 || s > 14)) ? "studenta" : "studenata";
    }
}
