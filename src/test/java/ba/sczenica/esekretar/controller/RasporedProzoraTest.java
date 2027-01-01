package ba.sczenica.esekretar.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import atlantafx.base.theme.PrimerLight;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Boravak;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.SazetakDugovanja;
import ba.sczenica.esekretar.model.Uplata;
import ba.sczenica.esekretar.service.AkademskaGodinaService;
import ba.sczenica.esekretar.service.IzvjestajService;
import ba.sczenica.esekretar.service.ObracunUplata;
import ba.sczenica.esekretar.service.UplataService;
import ba.sczenica.esekretar.service.ValidacijaException;
import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * BUGOVI.md 29, 30 i 31: raspored matrice uplata i dijaloga s porukom o grešci u pravom prozoru.
 * Test otvara prozore, pa se preskače na CI-ju i gdje nema ekrana.
 */
class RasporedProzoraTest {

    static final BigDecimal CIJENA = new BigDecimal("165.00");
    static final LocalDate DANAS = LocalDate.of(2026, 12, 24);
    static final int STUDENATA = 225;

    final UplataService uplataService = mock(UplataService.class);
    final AkademskaGodinaService godinaService = mock(AkademskaGodinaService.class);
    AkademskaGodina ag;
    Stage prozor;

    @BeforeAll
    static void pokreniJavaFx() throws Exception {
        assumeTrue(System.getenv("CI") == null, "Na CI-ju nema ekrana.");
        CompletableFuture<Void> spreman = new CompletableFuture<>();
        try {
            Platform.startup(() -> spreman.complete(null));
        } catch (IllegalStateException e) {
            spreman.complete(null); // već pokrenuto u drugom testu
        } catch (UnsupportedOperationException e) {
            assumeTrue(false, "Nema ekrana: " + e.getMessage());
        }
        spreman.get(20, TimeUnit.SECONDS);
        Platform.setImplicitExit(false);
        naFx(() -> {
            Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
            return null;
        });
    }

    @BeforeEach
    void setUp() {
        ag = new AkademskaGodina("2026/2027", LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 15));
        ag.setId(3L);
        ag.setAktivna(true);
        List<KarticaUplata> kartice = new ArrayList<>();
        for (long i = 1; i <= STUDENATA; i++) {
            kartice.add(kartica(i, i % 20 != 0));
        }
        when(godinaService.getSve()).thenReturn(List.of(ag));
        when(uplataService.danas()).thenReturn(DANAS);
        when(uplataService.getMatrica(3L)).thenReturn(kartice);
        when(uplataService.getDugovanja(anyLong(), any(), anyBoolean())).thenReturn(List.of());
        when(uplataService.getZaPovrat(anyLong(), any())).thenReturn(List.of());
        when(uplataService.getSazetak(anyLong(), any(), any()))
                .thenReturn(new SazetakDugovanja(0, BigDecimal.ZERO, YearMonth.from(DANAS), BigDecimal.ZERO));
        when(uplataService.getUplata(anyLong(), anyInt())).thenReturn(Optional.empty());
    }

    @AfterEach
    void zatvori() throws Exception {
        naFx(() -> {
            List.copyOf(Window.getWindows()).forEach(Window::hide);
            return null;
        });
    }

    KarticaUplata kartica(long prijavaId, boolean platioDecembar) {
        List<Uplata> uplate = new ArrayList<>();
        for (int mjesec : platioDecembar ? new int[] {10, 11, 12} : new int[] {10, 11}) {
            Uplata u = new Uplata();
            u.setPrijavaId(prijavaId);
            u.setMjesec(mjesec);
            u.setIznos(CIJENA);
            u.setDatumUplate(LocalDate.of(2026, mjesec, 5));
            uplate.add(u);
        }
        Boravak boravak = new Boravak(prijavaId, "Prezime" + prijavaId, "Ime", "Roditelj", "46",
                LocalDate.of(2026, 10, 1), null);
        return ObracunUplata.obracunaj(ag, CIJENA, List.of(boravak), uplate, DANAS);
    }

    /** BUGOVI.md 29 */
    @Test
    void kolonaDugSeVidiPoslijeUplateIPromjeneFiltera() throws Exception {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/view/uplate.fxml"));
        loader.setControllerFactory(
                k -> new UplateController(uplataService, godinaService, mock(IzvjestajService.class)));
        naFx(() -> {
            Parent ekran = loader.load();
            prozor = new Stage();
            prozor.setScene(new Scene(ekran, 1240, 800));
            prozor.getScene().getStylesheets().add(getClass().getResource("/css/app.css").toExternalForm());
            prozor.show();
            return null;
        });
        UplateController controller = loader.getController();
        CheckBox samoDuznici = (CheckBox) loader.getNamespace().get("samoDuznici");
        TableView<?> matrica = (TableView<?>) loader.getNamespace().get("matrica");
        provjeriKolone(matrica, "poslije otvaranja");

        naFx(() -> {
            controller.osvjezi(); // isto što i poslije snimljene uplate
            return null;
        });
        provjeriKolone(matrica, "poslije uplate");

        for (boolean ukljuceno : new boolean[] {true, false}) {
            naFx(() -> {
                samoDuznici.setSelected(ukljuceno);
                return null;
            });
            provjeriKolone(matrica, "samo dužnici = " + ukljuceno);
        }

        for (double sirina : new double[] {900, 1100, 1500}) {
            naFx(() -> {
                prozor.setWidth(sirina);
                return null;
            });
            naFx(() -> {
                controller.osvjezi();
                return null;
            });
            provjeriKolone(matrica, "širina prozora " + sirina);
        }
    }

    private static void provjeriKolone(TableView<?> matrica, String kada) throws Exception {
        sacekajRaspored();
        naFx(() -> {
            Node tijelo = matrica.lookup(".clipped-container");
            double vidljivo = tijelo.getLayoutBounds().getWidth();
            double sirina = matrica.getVisibleLeafColumns().stream().mapToDouble(TableColumn::getWidth).sum();
            boolean pomjeranje = matrica.getColumnResizePolicy() == TableView.UNCONSTRAINED_RESIZE_POLICY;
            if (!pomjeranje) {
                assertTrue(sirina <= vidljivo + 1, kada + ": kolone " + sirina + ", vidljivo " + vidljivo);
            }
            TableColumn<?, ?> dug = matrica.getColumns().getLast();
            assertEquals("DUG", dug.getText());
            for (Node n : matrica.lookupAll(".table-cell")) {
                if (n instanceof TableCell<?, ?> c && c.getTableColumn() == dug && c.isVisible() && !c.isEmpty()) {
                    assertEquals(dug.getWidth(), c.getWidth(), 1, kada + ": ćelija DUG prati zaglavlje");
                }
            }
            return null;
        });
    }

    /** BUGOVI.md 30 */
    @Test
    void dugmadSeVideKadUnosUplateJaviGresku() throws Exception {
        String poruka = "Iznos mora biti tačno 165,00 KM (cijena za akademsku godinu 2026/2027). "
                + "Rate, djelimične i uvećane uplate nisu dozvoljene, pa ovakva uplata ne može biti snimljena.";
        when(uplataService.evidentiraj(anyLong(), anyInt(), any(), any(), any(), any()))
                .thenThrow(new ValidacijaException(poruka));
        List<KarticaUplata> studenti = uplataService.getMatrica(3L);
        naFx(() -> {
            prozor = new Stage();
            prozor.setScene(new Scene(new Label("vlasnik"), 1000, 700));
            prozor.show();
            Platform.runLater(() -> UnosUplateDijalogController.prikazi(prozor, uplataService, ag, studenti,
                    20L, 12));
            return null;
        });
        sacekajRaspored();
        DialogPane dijalog = naFx(() -> (DialogPane) Window.getWindows().stream()
                .filter(w -> w != prozor).findFirst().orElseThrow().getScene().getRoot());
        double prije = naFx(() -> dijalog.getScene().getWindow().getHeight());
        provjeriDugmad(dijalog, "prije greške");

        naFx(() -> {
            ((TextField) dijalog.lookup("#iznosPolje")).setText("100");
            dugme(dijalog, "Snimi uplatu").fire();
            return null;
        });
        sacekajRaspored();
        assertEquals(poruka, naFx(() -> ((Label) dijalog.lookup("#greskaLabel")).getText()));
        provjeriDugmad(dijalog, "poslije greške");

        // drugi mjesec sakrije poruku, pa se prozor vrati na početnu visinu
        naFx(() -> {
            ((ComboBox<?>) dijalog.lookup("#mjesecPolje")).getSelectionModel().select(3);
            return null;
        });
        sacekajRaspored();
        provjeriDugmad(dijalog, "poslije ispravke");
        assertEquals(prije, naFx(() -> dijalog.getScene().getWindow().getHeight()), 1);
    }

    /** BUGOVI.md 31 */
    @ParameterizedTest
    @ValueSource(strings = {"zaduzenje-studenta-dijalog", "zaduzenje-dijalog", "premjestaj-dijalog",
            "razduzenje-dijalog", "soba-dijalog", "odbij-dijalog", "unos-uplate-dijalog"})
    void dugmadSeVideKadDijalogPokazePoruku(String fxml) throws Exception {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/view/" + fxml + ".fxml"));
        loader.setControllerFactory(RasporedProzoraTest::saLaznimServisima);
        DialogPane dijalog = naFx(() -> {
            DialogPane pane = loader.load();
            pane.setHeaderText("Naslov");
            prozor = new Stage();
            prozor.setScene(new Scene(new Label("vlasnik"), 1000, 700));
            prozor.show();
            Dialog<ButtonType> d = new Dialog<>();
            d.initOwner(prozor);
            d.setDialogPane(pane);
            d.show();
            return pane;
        });
        sacekajRaspored();
        provjeriDugmad(dijalog, fxml + " bez poruke");

        Label greska = (Label) loader.getNamespace().get("greskaLabel");
        for (String poruka : List.of("Izaberite sobu.",
                "Soba više nema slobodno mjesto za ovog studenta. Osvježite ekran, izaberite drugu sobu i pokušajte "
                        + "ponovo. Ako se greška ponovi, provjerite da li je student već zadužen.")) {
            naFx(() -> {
                greska.setText(poruka);
                greska.setManaged(true);
                greska.setVisible(true);
                return null;
            });
            sacekajRaspored();
            provjeriDugmad(dijalog, fxml + " uz poruku od " + poruka.length() + " slova");
        }
    }

    private static Object saLaznimServisima(Class<?> kontroler) {
        try {
            Constructor<?> c = kontroler.getDeclaredConstructors()[0];
            c.setAccessible(true);
            return c.newInstance(Arrays.stream(c.getParameterTypes()).map(t -> mock(t)).toArray());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void provjeriDugmad(DialogPane dijalog, String kada) throws Exception {
        naFx(() -> {
            for (ButtonType tip : dijalog.getButtonTypes()) {
                Button d = (Button) dijalog.lookupButton(tip);
                double dno = d.localToScene(d.getLayoutBounds()).getMaxY();
                assertTrue(dno <= dijalog.getScene().getHeight(),
                        kada + ": " + d.getText() + " na " + dno + ", prozor " + dijalog.getScene().getHeight());
            }
            return null;
        });
    }

    private static Button dugme(DialogPane dijalog, String tekst) {
        return dijalog.getButtonTypes().stream().map(t -> (Button) dijalog.lookupButton(t))
                .filter(b -> b.getText().equals(tekst)).findFirst().orElseThrow();
    }

    /** Raspored tabele se smiri tek poslije nekoliko iscrtavanja. */
    static void sacekajRaspored() throws Exception {
        for (int i = 0; i < 10; i++) {
            Thread.sleep(50);
            naFx(() -> null);
        }
    }

    static <T> T naFx(Callable<T> posao) throws Exception {
        CompletableFuture<T> rezultat = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                rezultat.complete(posao.call());
            } catch (Throwable t) {
                rezultat.completeExceptionally(t);
            }
        });
        return rezultat.get(20, TimeUnit.SECONDS);
    }
}
