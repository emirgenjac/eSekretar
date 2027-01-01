package ba.sczenica.esekretar.controller;

import static ba.sczenica.esekretar.controller.RasporedProzoraTest.naFx;
import static ba.sczenica.esekretar.controller.RasporedProzoraTest.sacekajRaspored;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.KandidatZaPrenos;
import ba.sczenica.esekretar.model.ListaCekanja;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.RedListeCekanja;
import ba.sczenica.esekretar.model.SobeSazetak;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.StudentPregledRed;
import ba.sczenica.esekretar.service.AkademskaGodinaService;
import ba.sczenica.esekretar.service.CijenaService;
import ba.sczenica.esekretar.service.IzvjestajService;
import ba.sczenica.esekretar.service.ListaCekanjaService;
import ba.sczenica.esekretar.service.PrenosService;
import ba.sczenica.esekretar.service.PrijavaService;
import ba.sczenica.esekretar.service.StudentService;
import ba.sczenica.esekretar.service.ValidacijaException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.LongStream;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * BUGOVI.md 34-37 i 39: bugovi iz ručnog testa studenata, liste čekanja i prenosa (T-03).
 * Test otvara prozore, pa se preskače na CI-ju i gdje nema ekrana.
 */
class EkraniStudenataTest {

    final StudentService studentService = mock(StudentService.class);
    final PrijavaService prijavaService = mock(PrijavaService.class);
    final AkademskaGodinaService godinaService = mock(AkademskaGodinaService.class);
    AkademskaGodina ag;
    FXMLLoader loader;

    @BeforeAll
    static void pokreniJavaFx() throws Exception {
        RasporedProzoraTest.pokreniJavaFx();
    }

    @BeforeEach
    void setUp() {
        ag = godina(3L, 2026);
        ag.setAktivna(true);
        when(godinaService.getAktivna()).thenReturn(ag);
    }

    @AfterEach
    void zatvori() throws Exception {
        naFx(() -> {
            List.copyOf(Window.getWindows()).forEach(Window::hide);
            return null;
        });
    }

    static AkademskaGodina godina(long id, int od) {
        AkademskaGodina g = new AkademskaGodina(od + "/" + (od + 1), LocalDate.of(od, 10, 1),
                LocalDate.of(od + 1, 7, 15));
        g.setId(id);
        return g;
    }

    /** Ekran u prozoru široko i visoko koliko mu ostane u početnom prozoru aplikacije (1100x700). */
    void otvori(String fxml, Object kontroler) throws Exception {
        loader = new FXMLLoader(getClass().getResource("/view/" + fxml + ".fxml"));
        loader.setControllerFactory(k -> kontroler);
        naFx(() -> {
            Parent ekran = loader.load();
            Stage prozor = new Stage();
            prozor.setScene(new Scene(ekran, 893, 605));
            prozor.getScene().getStylesheets().add(getClass().getResource("/css/app.css").toExternalForm());
            prozor.show();
            return null;
        });
        sacekajRaspored();
    }

    @SuppressWarnings("unchecked")
    <T> T polje(String id) {
        return (T) loader.getNamespace().get(id);
    }

    void klik(String id) throws Exception {
        naFx(() -> {
            this.<Button>polje(id).fire();
            return null;
        });
        sacekajRaspored();
    }

    // --- kartica studenta ---

    void otvoriKarticu() throws Exception {
        when(studentService.getStudent(5L)).thenAnswer(i -> {
            Student s = new Student();
            s.setId(5L);
            s.setPrezime("Karić");
            s.setIme("Amar");
            s.setSpol(Spol.M);
            s.setJmbg("0101004170111");
            return s;
        });
        when(prijavaService.getPrijava(5L, 3L)).thenAnswer(i -> {
            Prijava p = new Prijava();
            p.setId(9L);
            p.setStudentId(5L);
            p.setAkademskaGodinaId(3L);
            p.setStatus(StatusPrijave.PRIJAVLJEN);
            p.setBrojUgovora("stari");
            return Optional.of(p);
        });
        StudentFormaController c = new StudentFormaController(studentService, prijavaService, godinaService);
        otvori("student-forma", c);
        naFx(() -> {
            c.otvori(5L);
            this.<TabPane>polje("tabovi").getSelectionModel().select(1);
            return null;
        });
        sacekajRaspored();
    }

    /** BUGOVI.md 34 */
    @Test
    void snimiUZaglavljuSnimiIIzmjeneNaPrijavi() throws Exception {
        otvoriKarticu();
        naFx(() -> {
            this.<TextField>polje("txtUgovor").setText("09-130/26");
            return null;
        });
        klik("btnSnimi");

        org.mockito.ArgumentCaptor<Prijava> snimljena = org.mockito.ArgumentCaptor.forClass(Prijava.class);
        verify(prijavaService).izmijeni(snimljena.capture());
        assertEquals("09-130/26", snimljena.getValue().getBrojUgovora());
        verify(studentService).izmijeni(any());
        assertTrue(naFx(() -> this.<Label>polje("lblPoruka").getText()).startsWith("Student i prijava su snimljeni."));
    }

    /** BUGOVI.md 34 */
    @Test
    void snimiBezIzmjenaNaPrijaviNeDiraPrijavu() throws Exception {
        otvoriKarticu();
        klik("btnSnimi");

        verify(studentService).izmijeni(any());
        verify(prijavaService, never()).izmijeni(any());
    }

    /** BUGOVI.md 34 */
    @Test
    void neispravnaPrijavaOstajeNaFormi() throws Exception {
        otvoriKarticu();
        doThrow(new ValidacijaException(Map.of("brojUgovora", "Ugovor već postoji.")))
                .when(prijavaService).izmijeni(any());
        naFx(() -> {
            this.<TextField>polje("txtUgovor").setText("zauzet");
            return null;
        });
        klik("btnSnimi");

        verify(studentService, never()).izmijeni(any());
        assertEquals("zauzet", naFx(() -> this.<TextField>polje("txtUgovor").getText()));
        assertEquals("Ugovor već postoji.", naFx(() -> this.<Label>polje("lblPoruka").getText()));
    }

    /** BUGOVI.md 35 */
    @Test
    void sveGreskeSeVideNaFormi() throws Exception {
        when(studentService.kreiraj(any())).thenThrow(new ValidacijaException(Map.of(
                "prezime", "Prezime je obavezno polje.", "ime", "Ime je obavezno polje.",
                "spol", "Spol je obavezan.", "jmbg", "JMBG je obavezan.")));
        StudentFormaController c = new StudentFormaController(studentService, prijavaService, godinaService);
        otvori("student-forma", c);
        naFx(() -> {
            c.otvori(null);
            return null;
        });
        klik("btnSnimi");

        naFx(() -> {
            Label poruka = polje("lblPoruka");
            assertEquals(4, poruka.getText().lines().count());
            assertTrue(poruka.getHeight() >= poruka.prefHeight(poruka.getWidth()) - 1,
                    "visina " + poruka.getHeight() + ", treba " + poruka.prefHeight(poruka.getWidth()));
            return null;
        });
    }

    // --- lista studenata ---

    static StudentPregledRed red(long id) {
        return new StudentPregledRed(id, id, "Ime", "Prezime" + id, null, null, null, null, null, null, Spol.M, null,
                null, null, null, false, null, null, null, false, StatusPrijave.PRIJAVLJEN, null, null, null, null,
                null, null, null, null, false, false, null, null, null);
    }

    /** BUGOVI.md 36 */
    @Test
    void redniBrojeviOstajuPoslijeFiltera() throws Exception {
        when(studentService.getPregled(3L)).thenReturn(LongStream.rangeClosed(1, 30)
                .mapToObj(EkraniStudenataTest::red).toList());
        otvori("studenti", new StudentiController(studentService, godinaService));
        provjeriRedneBrojeve(30);
        for (String tekst : List.of("Prezime7", "", "Prezime2", "", "nema", "")) {
            naFx(() -> {
                this.<TextField>polje("txtPretraga").setText(tekst);
                return null;
            });
            sacekajRaspored();
            provjeriRedneBrojeve(switch (tekst) {
                case "" -> 30;
                case "Prezime2" -> 11;
                case "Prezime7" -> 1;
                default -> 0;
            });
        }
    }

    private void provjeriRedneBrojeve(int ocekivano) throws Exception {
        naFx(() -> {
            TableView<?> tabela = polje("tabela");
            assertEquals(ocekivano, tabela.getItems().size());
            for (Node n : tabela.lookupAll(".table-cell")) {
                if (n instanceof TableCell<?, ?> c && c.getTableRow() != null && !c.getTableRow().isEmpty()
                        && c.getTableRow().isVisible() && "R.br.".equals(c.getTableColumn().getText())) {
                    assertEquals(String.valueOf(c.getIndex() + 1), c.getText());
                }
            }
            return null;
        });
    }

    // --- prenos ---

    /** BUGOVI.md 37 */
    @Test
    void prenosStaneUPocetniProzor() throws Exception {
        PrenosService prenos = mock(PrenosService.class);
        AkademskaGodina cilj = godina(4L, 2027);
        when(prenos.getGodine()).thenReturn(List.of(cilj, ag));
        when(prenos.getCiljneGodine(3L)).thenReturn(List.of(cilj));
        when(prenos.getKandidati(anyLong(), anyLong())).thenReturn(LongStream.rangeClosed(1, 20)
                .mapToObj(i -> new KandidatZaPrenos(i, i, "Ime", "Prezime" + i, null, StatusPrijave.PRIMLJEN,
                        "Mašinski fakultet", "II", 4, 2025, null, null, false, null)).toList());
        otvori("prenos", new PrenosController(prenos));
        provjeriPrenos("odabir");
        klik("btnDalje");
        provjeriPrenos("potvrda");
    }

    private void provjeriPrenos(String korak) throws Exception {
        naFx(() -> {
            Button dalje = polje("btnDalje");
            double dno = dalje.localToScene(dalje.getLayoutBounds()).getMaxY();
            assertTrue(dno <= dalje.getScene().getHeight(), korak + ": dugme na " + dno);
            for (Node n : this.<Parent>polje("boxFilteri").getChildrenUnmodifiable()) {
                if (n instanceof Label l) {
                    assertTrue(l.getWidth() >= l.prefWidth(-1) - 1, korak + ": odsječeno " + l.getText());
                }
            }
            return null;
        });
    }

    // --- lista čekanja ---

    /** BUGOVI.md 39 */
    @Test
    void izmjenaBodovaImaDugmadNaBosanskom() throws Exception {
        ListaCekanjaService lista = mock(ListaCekanjaService.class);
        RedListeCekanja r = mock(RedListeCekanja.class);
        when(r.naListi()).thenReturn(true);
        when(r.spol()).thenReturn(Spol.M);
        when(r.status()).thenReturn(StatusPrijave.LISTA_CEKANJA);
        when(r.prijavaId()).thenReturn(7L);
        when(lista.getLista(3L)).thenReturn(new ListaCekanja(List.of(r), List.of(), List.of()));
        when(lista.getSlobodnaMjesta()).thenReturn(new SobeSazetak(10, 1, 5, 4));
        otvori("lista-cekanja", new ListaCekanjaController(lista, godinaService, mock(CijenaService.class),
                mock(IzvjestajService.class)));
        TableView<?> tabela = polje("tabela");
        Platform.runLater(() -> tabela.lookupAll(".table-cell").stream()
                .filter(n -> n instanceof TableCell<?, ?> c && !c.isEmpty()
                        && "Bodovi".equals(c.getTableColumn().getText()))
                .findFirst().orElseThrow()
                .fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 1, 1, 1, 1, MouseButton.PRIMARY, 2, false, false,
                        false, false, true, false, false, true, false, true, null)));
        sacekajRaspored();
        DialogPane dijalog = naFx(() -> Window.getWindows().stream().map(w -> w.getScene().getRoot())
                .filter(DialogPane.class::isInstance).map(DialogPane.class::cast).findFirst().orElseThrow());
        assertEquals(List.of("U redu", "Odustani"), naFx(() -> dijalog.getButtonTypes().stream()
                .map(b -> ((Button) dijalog.lookupButton(b)).getText()).toList()));

        naFx(() -> {
            dijalog.lookupAll(".text-field").forEach(n -> ((TextField) n).setText("41,50"));
            return null;
        });
        Platform.runLater(() -> ((Button) dijalog.lookupButton(dijalog.getButtonTypes().getFirst())).fire());
        sacekajRaspored();
        verify(lista).izmijeniBodove(7L, new java.math.BigDecimal("41.50"));
    }
}
