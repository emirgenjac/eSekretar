package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.ValidacijaException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.function.Consumer;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.stage.Window;

/**
 * Dijalog "Odbij prijavu" (D05-06). Isti je za listu čekanja i karticu studenta; razlog šalje akciji koju
 * dobije (servis), a greške servisa (prazan razlog, nedozvoljen prelaz) ostaju u dijalogu.
 */
public class OdbijDijalogController {

    static final String NASLOV = "Odbij prijavu";

    private Consumer<String> akcija = r -> { };

    @FXML private DialogPane dialogPane;
    @FXML private TextArea razlogPolje;
    @FXML private Label greskaLabel;
    @FXML private Label datumLabel;
    @FXML private Label infoLabel;
    @FXML private ButtonType odbijTip;

    /**
     * @param opisStudenta npr. "Mujkić (Senad) Haris (M, rang 2)"
     * @param akcija       snima odbijanje s upisanim razlogom; baca ValidacijaException ili PoslovnoPraviloException
     * @return true ako je prijava odbijena
     */
    public static boolean prikazi(Window vlasnik, String opisStudenta, StatusPrijave trenutni,
                                  Consumer<String> akcija) {
        FXMLLoader loader = new FXMLLoader(OdbijDijalogController.class.getResource("/view/odbij-dijalog.fxml"));
        DialogPane pane;
        try {
            pane = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        OdbijDijalogController c = loader.getController();
        c.akcija = akcija;
        pane.setHeaderText(NASLOV + " · " + opisStudenta);
        c.infoLabel.setText("Status: " + trenutni.getOpis() + " → odbijen. Odbijena prijava se više ne može "
                + "primiti u ovu AG. Razlog ostaje u historiji statusa.");

        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(vlasnik);
        d.setTitle(NASLOV);
        d.setDialogPane(pane);
        d.setOnShown(e -> c.razlogPolje.requestFocus());
        return d.showAndWait().filter(b -> b == c.odbijTip).isPresent();
    }

    @FXML
    private void initialize() {
        datumLabel.setText(UnosFormat.datum(LocalDate.now()));
        ProzorDijaloga.pratiPoruke(dialogPane, greskaLabel);
        sakrijGresku();
        razlogPolje.textProperty().addListener((o, s, n) -> sakrijGresku());

        Button odbij = (Button) dialogPane.lookupButton(odbijTip);
        odbij.getStyleClass().add("danger");
        odbij.addEventFilter(ActionEvent.ACTION, e -> {
            if (!odbij()) {
                e.consume();
            }
        });
    }

    private boolean odbij() {
        String razlog = razlogPolje.getText();
        if (razlog == null || razlog.isBlank()) {
            prikaziGresku("Razlog odbijanja je obavezan.");
            return false;
        }
        try {
            akcija.accept(razlog);
            return true;
        } catch (ValidacijaException e) {
            prikaziGresku(e.getGreske().getOrDefault("razlog", e.getMessage()));
            return false;
        } catch (PoslovnoPraviloException e) {
            prikaziGresku(e.getMessage());
            return false;
        }
    }

    private void prikaziGresku(String poruka) {
        greskaLabel.setText(poruka);
        greskaLabel.setManaged(true);
        greskaLabel.setVisible(true);
        if (!razlogPolje.getStyleClass().contains("lc-polje-greska")) {
            razlogPolje.getStyleClass().add("lc-polje-greska");
        }
    }

    private void sakrijGresku() {
        greskaLabel.setManaged(false);
        greskaLabel.setVisible(false);
        razlogPolje.getStyleClass().remove("lc-polje-greska");
    }
}
