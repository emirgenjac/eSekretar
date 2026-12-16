package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.ExcelPregledDao;
import ba.sczenica.esekretar.dao.SobaDao;
import ba.sczenica.esekretar.excel.ExcelRed;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Kanton;
import ba.sczenica.esekretar.model.RazlogRazduzenja;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.util.TransactionManager;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** ESK-26: red bez JMBG-a iz primjera ne prolazi validaciju. */
@ExtendWith(MockitoExtension.class)
class ExcelUvozServiceTest {

    @Mock StudentService studenti;
    @Mock PrijavaService prijave;
    @Mock SmjestajService smjestaj;
    @Mock UplataService uplate;
    @Mock SobaDao sobaDao;
    @Mock ExcelPregledDao pregledDao;
    @Mock AkademskaGodinaService godine;
    @Mock TransactionManager tx;

    static final LocalDate DANAS = LocalDate.of(2026, 12, 15);

    ExcelUvozService servis;

    @BeforeEach
    void setUp() {
        servis = new ExcelUvozService(studenti, prijave, smjestaj, uplate, sobaDao, pregledDao, godine, tx,
                Clock.fixed(DANAS.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault()));
        Kanton zdk = new Kanton();
        zdk.setId(1L);
        zdk.setSifra("ZDK");
        zdk.setNaziv("Zeničko-dobojski kanton");
        lenient().when(studenti.getKantoni()).thenReturn(List.of(zdk));
    }

    @Test
    void nemaJmbgJeGreska() {
        Soba soba = new Soba();
        soba.setBroj("19");
        when(sobaDao.findAll()).thenReturn(List.of(soba));
        ExcelRed red = new ExcelRed(2, false);
        red.prezime("Test");
        red.ime("Ana");
        red.spol("Z");
        red.kanton("ZDK");
        AkademskaGodina godina = new AkademskaGodina("2026/2027", LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 15));

        servis.validiraj(List.of(red), godina);

        assertFalse(red.ispravan());
        assertTrue(red.status().contains("nema JMBG"));
    }

    @Test
    void studentBezSobeJeIspravan() {
        when(sobaDao.findAll()).thenReturn(List.of());
        ExcelRed red = new ExcelRed(2, false);
        red.prezime("Test");
        red.ime("Ana");
        red.spol("Z");
        red.jmbg("1234567890123");
        red.uplate().put(10, new BigDecimal("165.00"));
        AkademskaGodina godina = new AkademskaGodina("2026/2027", LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 15));

        servis.validiraj(List.of(red), godina);

        assertTrue(red.ispravan(), red.status());
    }

    @Test
    void uvozIdeKrozServiseUJednojTransakciji() {
        when(tx.inTransaction(org.mockito.ArgumentMatchers.<Supplier<Integer>>any()))
                .thenAnswer(poziv -> poziv.<Supplier<Integer>>getArgument(0).get());
        when(studenti.kreiraj(any())).thenReturn(10L);
        when(prijave.kreiraj(any())).thenReturn(20L);
        Soba soba = new Soba();
        soba.setId(5L);
        soba.setBroj("19");
        when(sobaDao.findByBroj("19")).thenReturn(Optional.of(soba));

        ExcelRed red = new ExcelRed(2, true);
        red.prezime("Genjac");
        red.ime("Emir");
        red.spol("M");
        red.jmbg("1234567890123");
        red.soba("19");
        red.datumZaduzenja(LocalDate.of(2026, 10, 5));
        red.uplate().put(10, new BigDecimal("165.00"));
        AkademskaGodina godina = new AkademskaGodina("2026/2027",
                LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 15));
        godina.setId(3L);

        assertEquals(1, servis.uvezi(godina, List.of(red)));

        InOrder redoslijed = inOrder(studenti, prijave, smjestaj, uplate);
        redoslijed.verify(studenti).kreiraj(any());
        redoslijed.verify(prijave).kreiraj(any());
        redoslijed.verify(smjestaj).zaduzi(eq(20L), eq(5L), eq(LocalDate.of(2026, 10, 5)), isNull(), isNull());
        // AG još traje, pa je datum razduženja današnji, ne kraj AG (razduženje ne smije u budućnost)
        redoslijed.verify(smjestaj).razduzi(eq(20L), eq(DANAS),
                eq(RazlogRazduzenja.KRAJ_GODINE), any());
        redoslijed.verify(uplate).evidentiraj(eq(20L), eq(10), eq(new BigDecimal("165.00")),
                eq(LocalDate.of(2026, 10, 1)));
        verify(tx).inTransaction(org.mockito.ArgumentMatchers.<Supplier<Integer>>any());
    }

    @Test
    void uplataZaMjesecKojiNijePoceoIdeNaDanas() {
        LocalDate danas = LocalDate.of(2026, 12, 16);
        assertEquals(LocalDate.of(2026, 10, 1), ExcelUvozService.datumUplate(10, 2026, danas));
        assertEquals(LocalDate.of(2026, 12, 1), ExcelUvozService.datumUplate(12, 2026, danas));
        assertEquals(danas, ExcelUvozService.datumUplate(1, 2026, danas));
        assertEquals(danas, ExcelUvozService.datumUplate(7, 2026, danas));
    }

    @Test
    void redSaGreskomSeUvoziIJaviObavijest() {
        when(tx.inTransaction(org.mockito.ArgumentMatchers.<Supplier<Integer>>any()))
                .thenAnswer(poziv -> poziv.<Supplier<Integer>>getArgument(0).get());
        when(studenti.kreiraj(any())).thenReturn(10L);
        when(prijave.kreiraj(any())).thenReturn(20L);
        when(sobaDao.findAll()).thenReturn(List.of());
        NotifikacijaObjava obavijesti = mock(NotifikacijaObjava.class);
        ExcelUvozService saObavijestima = new ExcelUvozService(studenti, prijave, smjestaj, uplate,
                sobaDao, pregledDao, godine, tx, obavijesti);

        ExcelRed red = new ExcelRed(4, false);
        red.prezime("Softić");
        red.ime("Dino");
        red.spol("M");
        red.jmbg("1234567890123");
        red.kanton("NEPOZNAT");
        red.email("nije-email");
        red.soba("99");
        red.datumZaduzenja(LocalDate.of(2026, 10, 5));
        red.uplate().put(10, new BigDecimal("165.00"));
        AkademskaGodina godina = godina();

        saObavijestima.validiraj(List.of(red), godina);

        assertEquals(1, saObavijestima.uvezi(godina, List.of(red)));
        ArgumentCaptor<Student> student = ArgumentCaptor.forClass(Student.class);
        verify(studenti).kreiraj(student.capture());
        assertNull(student.getValue().getKantonId());
        assertNull(student.getValue().getEmail());
        verify(smjestaj, never()).zaduzi(any(), any(), any(), any(), any());
        verify(uplate, never()).evidentiraj(any(), org.mockito.ArgumentMatchers.anyInt(), any(), any());
        verify(obavijesti).objavi(eq("UVOZ_SOBA"), eq("Uvoz: soba ne postoji"), contains("Red 4"));
        verify(obavijesti).objavi(eq("UVOZ_KANTON"), eq("Uvoz: nepoznat kanton"), contains("Softić"));
        verify(obavijesti).objavi(eq("UVOZ_EMAIL"), eq("Uvoz: e-mail nije ispravan"), contains("Dino"));
    }

    @Test
    void redBezJmbgSeNeUvoziAliJaviObavijest() {
        when(sobaDao.findAll()).thenReturn(List.of());
        NotifikacijaObjava obavijesti = mock(NotifikacijaObjava.class);
        ExcelUvozService saObavijestima = new ExcelUvozService(studenti, prijave, smjestaj, uplate,
                sobaDao, pregledDao, godine, tx, obavijesti);
        ExcelRed red = new ExcelRed(2, false);
        red.prezime("Test");
        red.ime("Ana");
        red.spol("Z");
        AkademskaGodina godina = godina();

        saObavijestima.validiraj(List.of(red), godina);

        assertEquals(0, saObavijestima.uvezi(godina, List.of(red)));
        verify(studenti, never()).kreiraj(any());
        verify(tx, never()).inTransaction(org.mockito.ArgumentMatchers.<Supplier<Integer>>any());
        verify(obavijesti).objavi(eq("UVOZ_JMBG"), eq("Uvoz: nema JMBG"), contains("Red 2"));
    }

    private static AkademskaGodina godina() {
        AkademskaGodina godina = new AkademskaGodina("2026/2027",
                LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 15));
        godina.setId(3L);
        return godina;
    }
}
