package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.config.AppContext;
import ba.sczenica.esekretar.model.Korisnik;
import ba.sczenica.esekretar.service.KorisnikService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.Session;
import ba.sczenica.esekretar.service.ValidacijaException;
import ba.sczenica.esekretar.ui.AlertUtil;
import java.io.IOException;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

/** Ekran korisnika (FR-03). Zove samo KorisnikService. */
public class KorisniciController {

    private static final String NASLOV = "Korisnici";

    private final KorisnikService korisnikService;
    private final Session session;
    private final AppContext appContext;
    private boolean noviNalog;

    @FXML
    private TableView<Korisnik> tabela;
    @FXML
    private TableColumn<Korisnik, String> colEmail;
    @FXML
    private TableColumn<Korisnik, String> colIme;
    @FXML
    private TableColumn<Korisnik, String> colStatus;
    @FXML
    private Label lblForma;
    @FXML
    private TextField txtEmail;
    @FXML
    private TextField txtIme;
    @FXML
    private PasswordField txtLozinka;
    @FXML
    private PasswordField txtPonovo;
    @FXML
    private CheckBox chkAktivan;
    @FXML
    private Label lblPoruka;
    @FXML
    private Button btnDeaktiviraj;

    public KorisniciController(AppContext appContext) {
        this.appContext = appContext;
        this.korisnikService = appContext.korisnikService();
        this.session = appContext.session();
    }

    @FXML
    private void initialize() {
        colEmail.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getEmail()));
        colIme.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPrikaznoIme()));
        colStatus.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().isAktivan() ? "Aktivan" : "Deaktiviran"));
        tabela.getSelectionModel().selectedItemProperty().addListener((obs, stari, novi) -> {
            if (novi != null) {
                noviNalog = false;
                popuni(novi);
            }
        });
        osvjezi(null);
    }

    @FXML
    private void onNovi() {
        noviNalog = true;
        tabela.getSelectionModel().clearSelection();
        popuni(null);
        txtEmail.requestFocus();
    }

    @FXML
    private void onSacuvaj() {
        Long id = noviNalog ? null : idSelekcije();
        try {
            Korisnik sacuvan = korisnikService.sacuvaj(id, txtEmail.getText(), txtIme.getText(),
                    txtLozinka.getText(), txtPonovo.getText(), chkAktivan.isSelected());
            noviNalog = false;
            osvjezi(sacuvan.getId());
            poruka("Nalog je sačuvan.", true);
        } catch (ValidacijaException | PoslovnoPraviloException ex) {
            poruka(ex.getMessage(), false);
        }
    }

    @FXML
    private void onDeaktiviraj() {
        Korisnik izabran = tabela.getSelectionModel().getSelectedItem();
        if (noviNalog || izabran == null || !izabran.isAktivan()) {
            return;
        }
        if (!AlertUtil.confirm(NASLOV, "Deaktivirati nalog " + izabran.getEmail() + "? Neće se moći prijaviti.")) {
            return;
        }
        try {
            Korisnik sacuvan = korisnikService.sacuvaj(izabran.getId(), izabran.getEmail(),
                    izabran.getPrikaznoIme(), "", "", false);
            osvjezi(sacuvan.getId());
            poruka("Nalog je deaktiviran.", true);
        } catch (PoslovnoPraviloException ex) {
            poruka(ex.getMessage(), false);
        }
    }

    @FXML
    private void onMojaLozinka() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/view/promjena-lozinke.fxml"));
            loader.setControllerFactory(appContext.controllerFactory());
            Parent forma = loader.load();
            PromjenaLozinkeController unos = loader.getController();
            boolean traziEmail = !session.otvorena();
            String opis = traziEmail
                    ? "Prijava je trenutno isključena. Unesi e-mail naloga i trenutnu lozinku."
                    : "Prijavljeni ste kao " + session.korisnik().getPrikaznoIme() + ". Unesi trenutnu lozinku.";
            unos.postavi(traziEmail, opis);

            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle("Promjena lozinke");
            if (tabela.getScene() != null) {
                dialog.initOwner(tabela.getScene().getWindow());
            }
            dialog.getDialogPane().setContent(forma);
            unos.pratiVisinu(dialog.getDialogPane());
            ButtonType sacuvaj = new ButtonType("Sačuvaj", ButtonType.OK.getButtonData());
            dialog.getDialogPane().getButtonTypes().addAll(sacuvaj, AlertUtil.ODUSTANI);
            Button ok = (Button) dialog.getDialogPane().lookupButton(sacuvaj);
            ok.addEventFilter(ActionEvent.ACTION, e -> {
                try {
                    korisnikService.promijeniVlastituLozinku(unos.getEmail(), unos.getTrenutna(),
                            unos.getNova(), unos.getPonovo());
                } catch (ValidacijaException | PoslovnoPraviloException ex) {
                    unos.prikaziGresku(ex.getMessage());
                    e.consume();
                }
            });
            dialog.showAndWait().filter(sacuvaj::equals).ifPresent(b -> {
                osvjezi(idSelekcije());
                poruka("Lozinka je promijenjena.", true);
            });
        } catch (IOException ex) {
            AlertUtil.error(NASLOV, "Ne mogu otvoriti dijalog za lozinku.");
        }
    }

    private void osvjezi(Long izaberiId) {
        tabela.getItems().setAll(korisnikService.lista());
        Korisnik izbor = tabela.getItems().stream()
                .filter(k -> k.getId().equals(izaberiId))
                .findFirst()
                .orElse(null);
        if (izbor == null && !noviNalog && !tabela.getItems().isEmpty()) {
            izbor = tabela.getItems().getFirst();
        }
        if (izbor == null) {
            if (!noviNalog) {
                popuni(null);
            }
            return;
        }
        tabela.getSelectionModel().select(izbor);
        popuni(izbor);
    }

    private void popuni(Korisnik korisnik) {
        sakrijPoruku();
        boolean novi = korisnik == null;
        lblForma.setText(novi ? "Novi korisnik" : "Izmjena");
        txtEmail.setText(novi ? "" : korisnik.getEmail());
        txtIme.setText(novi ? "" : korisnik.getPrikaznoIme());
        txtLozinka.clear();
        txtPonovo.clear();
        txtLozinka.setPromptText(novi ? "najmanje 8 znakova" : "prazno = bez izmjene");
        chkAktivan.setSelected(novi || korisnik.isAktivan());
        btnDeaktiviraj.setDisable(novi || !korisnik.isAktivan());
    }

    private Long idSelekcije() {
        Korisnik izabran = tabela.getSelectionModel().getSelectedItem();
        return izabran == null ? null : izabran.getId();
    }

    private void poruka(String tekst, boolean uspjeh) {
        lblPoruka.getStyleClass().remove("uspjeh");
        if (!lblPoruka.getStyleClass().contains("poruka")) {
            lblPoruka.getStyleClass().add("poruka");
        }
        if (uspjeh) {
            lblPoruka.getStyleClass().add("uspjeh");
        }
        lblPoruka.setText(tekst);
        lblPoruka.setManaged(true);
        lblPoruka.setVisible(true);
    }

    private void sakrijPoruku() {
        lblPoruka.setManaged(false);
        lblPoruka.setVisible(false);
    }
}
