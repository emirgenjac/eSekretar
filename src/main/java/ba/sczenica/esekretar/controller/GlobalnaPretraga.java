package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.model.StudentPregledRed;
import ba.sczenica.esekretar.service.StudentService;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.animation.PauseTransition;
import javafx.concurrent.Task;
import javafx.geometry.Bounds;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Globalna pretraga u headeru (M-02, FR-14, FR-11). Dok korisnik kuca, poslije kratke pauze traži u bazi
 * u pozadini i pokaže popup s rezultatima; klik ili Enter otvara karticu studenta.
 * Strelica dolje prelazi u listu, Escape zatvara popup.
 */
public class GlobalnaPretraga {

    private static final Logger log = LoggerFactory.getLogger(GlobalnaPretraga.class);
    private static final Duration PAUZA = Duration.millis(250);
    private static final double VISINA_REDA = 46;

    private final TextField polje;
    private final StudentService studentService;
    private final Supplier<Long> aktivnaGodina;
    private final Consumer<Long> onOtvori;

    private final Popup popup = new Popup();
    private final ListView<StudentPregledRed> lista = new ListView<>();
    private final Label prazno = new Label();
    private final VBox sadrzaj = new VBox(lista);
    private final PauseTransition odgoda = new PauseTransition(PAUZA);
    /** Broj zadnje pokrenute pretrage; stariji rezultati koji stignu kasnije se odbacuju. */
    private final AtomicLong zadnja = new AtomicLong();

    public GlobalnaPretraga(TextField polje, StudentService studentService, Supplier<Long> aktivnaGodina,
                            Consumer<Long> onOtvori) {
        this.polje = Objects.requireNonNull(polje);
        this.studentService = Objects.requireNonNull(studentService);
        this.aktivnaGodina = Objects.requireNonNull(aktivnaGodina);
        this.onOtvori = Objects.requireNonNull(onOtvori);

        sadrzaj.getStyleClass().add("pretraga-popup");
        var css = getClass().getResource("/css/studenti.css");
        if (css != null) {
            sadrzaj.getStylesheets().add(css.toExternalForm());
        }
        prazno.getStyleClass().add("pretraga-prazno");
        lista.setPrefWidth(460);
        lista.setCellFactory(l -> new RezultatCell());
        popup.getContent().add(sadrzaj);
        popup.setAutoHide(true);

        odgoda.setOnFinished(e -> pokreni());
        polje.textProperty().addListener((o, s, n) -> odgoda.playFromStart());
        polje.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DOWN && popup.isShowing() && !lista.getItems().isEmpty()) {
                lista.requestFocus();
                lista.getSelectionModel().selectFirst();
                e.consume();
            } else if (e.getCode() == KeyCode.ENTER) {
                odgoda.stop();
                if (popup.isShowing() && !lista.getItems().isEmpty()) {
                    otvori(lista.getItems().getFirst());
                } else {
                    pokreni();
                }
            } else if (e.getCode() == KeyCode.ESCAPE) {
                popup.hide();
            }
        });
        lista.setOnKeyPressed(e -> {
            StudentPregledRed red = lista.getSelectionModel().getSelectedItem();
            if (e.getCode() == KeyCode.ENTER && red != null) {
                otvori(red);
            } else if (e.getCode() == KeyCode.ESCAPE) {
                popup.hide();
                polje.requestFocus();
            }
        });
        lista.setOnMouseClicked(e -> {
            StudentPregledRed red = lista.getSelectionModel().getSelectedItem();
            if (red != null) {
                otvori(red);
            }
        });
    }

    private void pokreni() {
        String tekst = polje.getText() == null ? "" : polje.getText().strip();
        long broj = zadnja.incrementAndGet();
        if (tekst.length() < 2) {
            popup.hide();
            return;
        }
        Long godinaId = aktivnaGodina.get();
        Task<List<StudentPregledRed>> task = new Task<>() {
            @Override
            protected List<StudentPregledRed> call() {
                return studentService.globalnaPretraga(tekst, godinaId);
            }
        };
        task.setOnSucceeded(e -> {
            if (broj == zadnja.get()) {
                prikazi(tekst, task.getValue());
            }
        });
        task.setOnFailed(e -> {
            log.error("Globalna pretraga nije uspjela", task.getException());
            if (broj == zadnja.get()) {
                prikazi(tekst, null);
            }
        });
        Thread nit = new Thread(task, "globalna-pretraga");
        nit.setDaemon(true);
        nit.start();
    }

    /** rezultati == null znači da pretraga nije uspjela. */
    private void prikazi(String tekst, List<StudentPregledRed> rezultati) {
        if (polje.getScene() == null || polje.getScene().getWindow() == null) {
            return;
        }
        if (rezultati == null || rezultati.isEmpty()) {
            prazno.setText(rezultati == null ? "Pretraga trenutno ne radi. Pokušaj ponovo."
                    : "Nema studenata za „" + tekst + "“.");
            sadrzaj.getChildren().setAll(prazno);
        } else {
            lista.getItems().setAll(rezultati);
            lista.setPrefHeight(Math.min(rezultati.size(), 8) * VISINA_REDA + 6);
            sadrzaj.getChildren().setAll(lista);
            lista.scrollTo(0);
        }
        Bounds b = polje.localToScreen(polje.getBoundsInLocal());
        if (!popup.isShowing()) {
            popup.show(polje.getScene().getWindow(), b.getMinX(), b.getMaxY() + 4);
        } else {
            popup.setX(b.getMinX());
            popup.setY(b.getMaxY() + 4);
        }
    }

    private void otvori(StudentPregledRed red) {
        popup.hide();
        zadnja.incrementAndGet();
        odgoda.stop();
        polje.clear();
        onOtvori.accept(red.studentId());
    }

    /** Druga linija u popupu: identifikacija, pa podaci iz prijave u aktivnoj AG. */
    static String detalji(StudentPregledRed r) {
        List<String> dijelovi = new ArrayList<>();
        if (r.jmbg() != null) {
            dijelovi.add("JMBG " + r.jmbg());
        }
        if (r.strani()) {
            dijelovi.add("pasoš " + r.brojPasosa() + (r.drzava() == null ? "" : ", " + r.drzava()));
        }
        if (r.status() == null) {
            dijelovi.add("bez prijave u AG");
        } else {
            dijelovi.add(r.status().getOpis());
        }
        if (r.soba() != null) {
            dijelovi.add("soba " + r.soba());
        }
        if (r.brojUgovora() != null) {
            dijelovi.add("ugovor " + r.brojUgovora());
        }
        return String.join(" · ", dijelovi);
    }

    private static final class RezultatCell extends ListCell<StudentPregledRed> {
        private final Label ime = new Label();
        private final Label detalji = new Label();
        private final VBox box = new VBox(2, ime, detalji);

        RezultatCell() {
            ime.getStyleClass().add("pretraga-ime");
            detalji.getStyleClass().add("pretraga-detalji");
        }

        @Override
        protected void updateItem(StudentPregledRed r, boolean prazan) {
            super.updateItem(r, prazan);
            if (prazan || r == null) {
                setGraphic(null);
                return;
            }
            ime.setText(r.punoIme());
            detalji.setText(GlobalnaPretraga.detalji(r));
            setGraphic(box);
        }
    }
}
