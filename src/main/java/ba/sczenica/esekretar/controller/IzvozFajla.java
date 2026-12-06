package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.report.FormatIzvoza;
import ba.sczenica.esekretar.report.IzvozException;
import ba.sczenica.esekretar.report.TableData;
import ba.sczenica.esekretar.service.IzvjestajService;
import ba.sczenica.esekretar.ui.AlertUtil;
import java.awt.Desktop;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.prefs.Preferences;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;
import javafx.stage.Popup;
import javafx.stage.Window;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Zajednički izvoz izvještaja (i PDF kartice) s bilo kojeg ekrana (D-07 §9): FileChooser s predloženim nazivom u
 * posljednjem folderu izvoza, ekstenzija se doda sama, snimanje u pozadini (NFR-04) uz neaktivna dugmad,
 * pa obavijest "Izvještaj je snimljen" s dugmetom "Otvori folder".
 */
public final class IzvozFajla {

    private static final Logger log = LoggerFactory.getLogger(IzvozFajla.class);
    private static final String KLJUC_FOLDER = "izvoz.posljednjiFolder";

    private IzvozFajla() {
    }

    /**
     * @param podaci  pravi izvještaj (poziva se na UI niti, prije FileChoosera); null znači odustani
     * @param dugmad  dugmad koja su neaktivna dok izvoz traje
     */
    public static void izvezi(Window vlasnik, IzvjestajService servis, FormatIzvoza format,
                              Supplier<TableData> podaci, List<Button> dugmad) {
        TableData t;
        try {
            t = podaci.get();
        } catch (RuntimeException e) {
            AlertUtil.error("Izvoz", e.getMessage());
            return;
        }
        if (t == null) {
            return;
        }
        snimi(vlasnik, format, t.nazivFajla(), fajl -> servis.izvezi(t, format, fajl), "Izvještaj je snimljen",
                dugmad);
    }

    /**
     * Isti tok za bilo koji fajl (npr. PDF kartica studenta): FileChooser, posao u pozadini, obavijest.
     *
     * @param posao     pravi i snima fajl; poziva se na pozadinskoj niti
     * @param poruka    tekst obavijesti prije naziva fajla, npr. "Kartica je snimljena"
     */
    public static void snimi(Window vlasnik, FormatIzvoza format, String predlozeniNaziv, Consumer<Path> posao,
                             String poruka, List<Button> dugmad) {
        FileChooser fc = new FileChooser();
        fc.setTitle("Izvezi " + format.naziv());
        fc.setInitialFileName(format.saEkstenzijom(predlozeniNaziv));
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(format.naziv(), "*." + format.ekstenzija()));
        posljednjiFolder().ifPresent(fc::setInitialDirectory);
        File izabran = fc.showSaveDialog(vlasnik);
        if (izabran == null) {
            return;
        }
        Path fajl = izabran.toPath().resolveSibling(format.saEkstenzijom(izabran.getName()));

        Task<Void> zadatak = new Task<>() {
            @Override
            protected Void call() {
                posao.accept(fajl);
                return null;
            }
        };
        dugmad.forEach(b -> b.setDisable(true));
        zadatak.setOnSucceeded(e -> {
            dugmad.forEach(b -> b.setDisable(false));
            zapamtiFolder(fajl.getParent());
            obavijest(vlasnik, poruka, fajl);
        });
        zadatak.setOnFailed(e -> {
            dugmad.forEach(b -> b.setDisable(false));
            Throwable g = zadatak.getException();
            log.warn("Izvoz nije uspio: {}", fajl, g);
            AlertUtil.error("Izvoz", g instanceof IzvozException ? g.getMessage()
                    : "Izvoz nije uspio: " + g.getMessage());
        });
        Thread nit = new Thread(zadatak, "izvoz-izvjestaja");
        nit.setDaemon(true);
        nit.start();
    }

    private static Optional<File> posljednjiFolder() {
        String s = prefs().get(KLJUC_FOLDER, null);
        if (s == null) {
            return Optional.empty();
        }
        File f = new File(s);
        return f.isDirectory() ? Optional.of(f) : Optional.empty();
    }

    private static void zapamtiFolder(Path folder) {
        if (folder != null) {
            prefs().put(KLJUC_FOLDER, folder.toString());
        }
    }

    private static Preferences prefs() {
        return Preferences.userNodeForPackage(IzvozFajla.class);
    }

    /** Toast u donjem desnom uglu prozora, nestaje sam poslije 6 sekundi. */
    private static void obavijest(Window vlasnik, String poruka, Path fajl) {
        Label tekst = new Label(poruka + ": " + fajl.getFileName());
        Button otvori = new Button("Otvori folder");
        HBox box = new HBox(12, tekst, otvori);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setStyle("-fx-background-color: #0f172a; -fx-background-radius: 6; -fx-padding: 10 14 10 14;");
        tekst.setStyle("-fx-text-fill: white; -fx-font-size: 13px;");
        Popup popup = new Popup();
        popup.getContent().add(box);
        popup.setAutoHide(true);
        otvori.setOnAction(e -> {
            popup.hide();
            otvoriFolder(fajl.getParent());
        });
        if (vlasnik == null) {
            return;
        }
        popup.show(vlasnik);
        Platform.runLater(() -> {
            popup.setX(vlasnik.getX() + vlasnik.getWidth() - box.getWidth() - 24);
            popup.setY(vlasnik.getY() + vlasnik.getHeight() - box.getHeight() - 48);
        });
        PauseTransition p = new PauseTransition(Duration.seconds(6));
        p.setOnFinished(e -> popup.hide());
        p.play();
    }

    private static void otvoriFolder(Path folder) {
        Thread nit = new Thread(() -> {
            try {
                if (!Desktop.isDesktopSupported() || !Files.isDirectory(folder)) {
                    throw new UnsupportedOperationException("Otvaranje foldera nije podržano.");
                }
                Desktop.getDesktop().open(folder.toFile());
            } catch (Exception ex) {
                Platform.runLater(() -> AlertUtil.info("Izvoz", "Fajl je u folderu: " + folder));
            }
        }, "otvori-folder");
        nit.setDaemon(true);
        nit.start();
    }
}
