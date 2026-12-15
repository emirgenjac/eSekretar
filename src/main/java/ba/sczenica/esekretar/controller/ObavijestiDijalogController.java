package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.model.Notifikacija;
import ba.sczenica.esekretar.service.NotifikacijaService;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

/** Modalni prozor zvonceta: sve obavijesti, brisanje jedne, zatvaranje. */
public class ObavijestiDijalogController {

    @FXML private ScrollPane scroll;

    private NotifikacijaService servis;
    private Runnable zatvori = () -> { };

    public static void prikazi(Window vlasnik, NotifikacijaService servis) {
        FXMLLoader loader = new FXMLLoader(ObavijestiDijalogController.class.getResource("/view/obavijesti-dijalog.fxml"));
        Parent korijen;
        try {
            korijen = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ObavijestiDijalogController c = loader.getController();
        c.servis = servis;
        c.osvjezi();

        Stage prozor = new Stage();
        prozor.initOwner(vlasnik);
        prozor.initModality(Modality.WINDOW_MODAL);
        prozor.setTitle("Obavijesti");
        Scene scena = new Scene(korijen);
        if (vlasnik != null && vlasnik.getScene() != null) {
            scena.getStylesheets().addAll(vlasnik.getScene().getStylesheets());
        }
        prozor.setScene(scena);
        c.zatvori = prozor::close;
        prozor.setOnShown(e -> centriraj(prozor, vlasnik));
        prozor.showAndWait();
    }

    @FXML
    private void onZatvori() {
        zatvori.run();
    }

    private void osvjezi() {
        List<Notifikacija> sve = servis.lista();
        VBox kutija = new VBox(8);
        kutija.setFillWidth(true);
        if (sve.isEmpty()) {
            Label nema = new Label("Nema obavijesti.");
            nema.getStyleClass().add("stu-prigusen");
            kutija.getChildren().add(nema);
        } else {
            for (Notifikacija n : sve) {
                kutija.getChildren().add(red(n));
            }
        }
        scroll.setContent(kutija);
    }

    private HBox red(Notifikacija n) {
        Label naslov = new Label((n.isProcita() ? "" : "● ") + n.getNaslov());
        naslov.getStyleClass().add("obavijest-naslov");
        naslov.setWrapText(true);
        naslov.setMaxWidth(Double.MAX_VALUE);

        boolean imaPoruku = n.getPoruka() != null && !n.getPoruka().isBlank();
        Label poruka = new Label(imaPoruku ? n.getPoruka() : "");
        poruka.getStyleClass().add("obavijest-poruka");
        poruka.setWrapText(true);
        poruka.setMaxWidth(Double.MAX_VALUE);
        poruka.setVisible(imaPoruku);
        poruka.setManaged(imaPoruku);

        VBox tekst = new VBox(4, naslov, poruka);
        tekst.setFillWidth(true);
        HBox.setHgrow(tekst, Priority.ALWAYS);

        Button obrisi = new Button("Obriši");
        obrisi.setMinWidth(Region.USE_PREF_SIZE);
        obrisi.setOnAction(e -> {
            servis.obrisi(n.getId());
            osvjezi();
        });

        HBox red = new HBox(tekst, obrisi);
        red.setAlignment(Pos.CENTER_LEFT);
        red.getStyleClass().add("obavijest-red");
        if (!n.isProcita()) {
            red.getStyleClass().add("obavijest-neprocitana");
        }
        return red;
    }

    private static void centriraj(Stage prozor, Window vlasnik) {
        if (vlasnik == null) {
            prozor.centerOnScreen();
            return;
        }
        prozor.setX(vlasnik.getX() + (vlasnik.getWidth() - prozor.getWidth()) / 2);
        prozor.setY(vlasnik.getY() + (vlasnik.getHeight() - prozor.getHeight()) / 2);
    }
}
