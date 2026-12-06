package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.ListaCekanja;
import ba.sczenica.esekretar.model.RedListeCekanja;
import ba.sczenica.esekretar.model.SobeSazetak;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StanjeSmjestaja;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StudentPregledRed;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** M-05: NOT pravila za studente (FR-18) - lista čekanja, boravak, fotografija, uvjerenja. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NotifikacijaPravilaStudenataTest {

    static final long AG = 3L;
    static final LocalDate DANAS = LocalDate.of(2026, 12, 6);
    static final ZoneId ZONA = ZoneId.of("Europe/Sarajevo");

    @Mock AkademskaGodinaDao godinaDao;
    @Mock ListaCekanjaService listaCekanjaService;
    @Mock StudentService studentService;
    @Mock NotifikacijaObjava notifikacije;

    NotifikacijaPravilaStudenata pravila;

    @BeforeEach
    void setUp() {
        AkademskaGodina ag = new AkademskaGodina("2026/2027", LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 15));
        ag.setId(AG);
        ag.setAktivna(true);
        when(godinaDao.findAktivna()).thenReturn(Optional.of(ag));
        when(listaCekanjaService.getLista(AG)).thenReturn(new ListaCekanja(List.of(), List.of(), List.of()));
        when(listaCekanjaService.getSlobodnaMjesta()).thenReturn(new SobeSazetak(74, 74, 0, 0));
        when(studentService.getPregled(AG)).thenReturn(List.of());
        Clock sat = Clock.fixed(DANAS.atTime(9, 0).atZone(ZONA).toInstant(), ZONA);
        pravila = new NotifikacijaPravilaStudenata(godinaDao, listaCekanjaService, studentService, notifikacije, sat);
    }

    // --- pomoćni redovi ---

    static StudentPregledRed student(long id, String prezime, StatusPrijave status, boolean strani,
                                     LocalDate boravakDo, boolean foto, boolean ljekarsko, boolean fakultetsko) {
        return new StudentPregledRed(id, status == null ? null : 100 + id, "Ime" + id, prezime, null, null, null,
                null, null, null, Spol.Z, null, null, strani ? null : "0101000170001", null, strani,
                strani ? "P" + id : null, strani ? "Turska" : null, boravakDo, foto, status,
                StanjeSmjestaja.AKTIVAN, null, "Pravni fakultet", "I", 4, 2026, DANAS.minusMonths(3), null,
                ljekarsko, fakultetsko, "19", DANAS.minusMonths(2), BigDecimal.ZERO);
    }

    static StudentPregledRed primljen(long id, String prezime) {
        return student(id, prezime, StatusPrijave.PRIMLJEN, false, null, true, true, true);
    }

    static StudentPregledRed strani(long id, String prezime, StatusPrijave status, LocalDate boravakDo) {
        return student(id, prezime, status, true, boravakDo, true, true, true);
    }

    static RedListeCekanja naListi(long id, Spol spol) {
        return new RedListeCekanja(id, id * 10, "Ime", "P" + id, null, spol, StatusPrijave.LISTA_CEKANJA,
                "Pravni fakultet", "I", new BigDecimal("40.00"), DANAS.minusMonths(3), null, false, null, null,
                null, (int) id);
    }

    static ListaCekanja lista(Spol... spolovi) {
        List<RedListeCekanja> redovi = new ArrayList<>();
        for (int i = 0; i < spolovi.length; i++) {
            redovi.add(naListi(i + 1, spolovi[i]));
        }
        return new ListaCekanja(redovi, List.of(), List.of());
    }

    // --- lista čekanja + slobodna mjesta ---

    @Test
    void listaCekanjaBezSlobodnihMjestaNemaObavijesti() {
        assertNull(NotifikacijaPravilaStudenata.porukaListeCekanja(lista(Spol.M, Spol.Z),
                new SobeSazetak(74, 74, 0, 0)));
    }

    @Test
    void slobodnaMjestaSamoZaDrugiSpolNisuRazlogZaObavijest() {
        // Na listi su samo mladići, a slobodna su samo ženska mjesta.
        assertNull(NotifikacijaPravilaStudenata.porukaListeCekanja(lista(Spol.M, Spol.M),
                new SobeSazetak(74, 71, 0, 3)));
    }

    @Test
    void listaCekanjaISlobodnaMjestaZaIstiSpol() {
        String poruka = NotifikacijaPravilaStudenata.porukaListeCekanja(lista(Spol.M, Spol.Z, Spol.Z, Spol.Z),
                new SobeSazetak(74, 70, 1, 3));
        assertEquals("Na listi čekanja su 4 studenta, a ima slobodnih mjesta: muška 1 (čeka 1), ženska 3 "
                + "(čeka 3). Primi ih na ekranu Lista čekanja.", poruka);
    }

    @Test
    void listaCekanjaSamoZenskaMjesta() {
        String poruka = NotifikacijaPravilaStudenata.porukaListeCekanja(lista(Spol.M, Spol.Z),
                new SobeSazetak(74, 72, 0, 2));
        assertEquals("Na listi čekanja su 2 studenta, a ima slobodnih mjesta: ženska 2 (čeka 1). "
                + "Primi ih na ekranu Lista čekanja.", poruka);
    }

    // --- boravak stranih studenata ---

    @Test
    void boravakIsticeUNarednih30DanaIliJeIstekao() {
        assertTrue(NotifikacijaPravilaStudenata.boravakIstice(
                strani(1, "A", StatusPrijave.PRIMLJEN, DANAS.plusDays(30)), DANAS));
        assertTrue(NotifikacijaPravilaStudenata.boravakIstice(
                strani(2, "B", StatusPrijave.PRIJAVLJEN, DANAS.minusDays(1)), DANAS));
        assertTrue(!NotifikacijaPravilaStudenata.boravakIstice(
                strani(3, "C", StatusPrijave.PRIMLJEN, DANAS.plusDays(31)), DANAS));
    }

    @Test
    void boravakSeNeGledaZaOdbijeneIseljeneIBezDatuma() {
        assertTrue(!NotifikacijaPravilaStudenata.boravakIstice(
                strani(1, "A", StatusPrijave.ODBIJEN, DANAS.plusDays(3)), DANAS));
        assertTrue(!NotifikacijaPravilaStudenata.boravakIstice(
                strani(2, "B", StatusPrijave.ISELJEN, DANAS.plusDays(3)), DANAS));
        assertTrue(!NotifikacijaPravilaStudenata.boravakIstice(
                strani(3, "C", StatusPrijave.PRIMLJEN, null), DANAS));
        assertTrue(!NotifikacijaPravilaStudenata.boravakIstice(
                strani(4, "D", null, DANAS.plusDays(3)), DANAS));
    }

    @Test
    void porukaBoravkaIdePoDatumuIKazeKomeJeIstekao() {
        String poruka = NotifikacijaPravilaStudenata.porukaBoravka(List.of(
                strani(1, "Yılmaz", StatusPrijave.PRIMLJEN, LocalDate.of(2026, 12, 20)),
                strani(2, "Kaya", StatusPrijave.PRIMLJEN, LocalDate.of(2026, 11, 30)),
                strani(3, "Demir", StatusPrijave.PRIMLJEN, LocalDate.of(2027, 6, 30))), DANAS);
        assertEquals("Boravak ističe ili je istekao: Kaya Ime2 (istekao 30.11.2026.), Yılmaz Ime1 (do 20.12.2026.). "
                + "Produžene datume upiši na kartici studenta.", poruka);
    }

    // --- fotografija i uvjerenja ---

    @Test
    void bezFotografijeBrojiSamoPrimljene() {
        String poruka = NotifikacijaPravilaStudenata.porukaBezFotografije(List.of(
                student(1, "Hasanović", StatusPrijave.PRIMLJEN, false, null, false, true, true),
                student(2, "Mujkić", StatusPrijave.LISTA_CEKANJA, false, null, false, true, true),
                student(3, "Bešić", StatusPrijave.PRIMLJEN, false, null, true, true, true)));
        assertEquals("1 primljeni student bez fotografije: Hasanović Ime1.", poruka);
        assertNull(NotifikacijaPravilaStudenata.porukaBezFotografije(List.of(primljen(4, "Zukić"))));
    }

    @Test
    void uvjerenjaKazuKojeFali() {
        String poruka = NotifikacijaPravilaStudenata.porukaUvjerenja(List.of(
                student(1, "A", StatusPrijave.PRIMLJEN, false, null, true, false, true),
                student(2, "B", StatusPrijave.PRIMLJEN, false, null, true, true, false),
                student(3, "C", StatusPrijave.PRIMLJEN, false, null, true, false, false),
                student(4, "D", StatusPrijave.PRIJAVLJEN, false, null, true, false, false)));
        assertEquals("3 primljena studenta bez uvjerenja: A Ime1 (ljekarsko), B Ime2 (fakultetsko), "
                + "C Ime3 (ljekarsko i fakultetsko).", poruka);
    }

    @Test
    void dugSpisakSeSkracuje() {
        List<StudentPregledRed> redovi = new ArrayList<>();
        for (int i = 1; i <= 7; i++) {
            redovi.add(student(i, "S" + i, StatusPrijave.PRIMLJEN, false, null, false, true, true));
        }
        String poruka = NotifikacijaPravilaStudenata.porukaBezFotografije(redovi);
        assertTrue(poruka.startsWith("7 primljenih studenata bez fotografije: S1 Ime1"), poruka);
        assertTrue(poruka.endsWith("S5 Ime5 i još 2."), poruka);
    }

    @Test
    void padeziZaBrojStudenata() {
        assertEquals("student", NotifikacijaPravilaStudenata.studenata(1));
        assertEquals("studenta", NotifikacijaPravilaStudenata.studenata(3));
        assertEquals("studenata", NotifikacijaPravilaStudenata.studenata(5));
        assertEquals("studenata", NotifikacijaPravilaStudenata.studenata(11));
        assertEquals("studenata", NotifikacijaPravilaStudenata.studenata(12));
        assertEquals("student", NotifikacijaPravilaStudenata.studenata(21));
        assertEquals("studenta", NotifikacijaPravilaStudenata.studenata(22));
    }

    // --- provjeri(): objava, bez ponavljanja, uklanjanje ---

    @Test
    void provjeraObjaviSvaCetiriPravila() {
        when(listaCekanjaService.getLista(AG)).thenReturn(lista(Spol.Z));
        when(listaCekanjaService.getSlobodnaMjesta()).thenReturn(new SobeSazetak(74, 73, 0, 1));
        when(studentService.getPregled(AG)).thenReturn(List.of(
                strani(1, "Yılmaz", StatusPrijave.PRIMLJEN, DANAS.plusDays(10)),
                student(2, "Hasanović", StatusPrijave.PRIMLJEN, false, null, false, false, true)));

        assertEquals(4, pravila.provjeri());

        verify(notifikacije).objavi(eq(NotifikacijaPravilaStudenata.LISTA_CEKANJA), eq("Lista čekanja"), anyString());
        verify(notifikacije).objavi(eq(NotifikacijaPravilaStudenata.BORAVAK), anyString(), contains("Yılmaz"));
        verify(notifikacije).objavi(eq(NotifikacijaPravilaStudenata.BEZ_FOTOGRAFIJE), anyString(),
                contains("Hasanović"));
        verify(notifikacije).objavi(eq(NotifikacijaPravilaStudenata.UVJERENJA), anyString(), contains("ljekarsko"));
    }

    @Test
    void istaPorukaSeNeObjavljujePonovo() {
        // TC-FR18-04. Provjera ide poslije svake promjene ekrana; bez ovoga bi svaki klik pravio toast.
        when(studentService.getPregled(AG)).thenReturn(List.of(
                student(1, "Hasanović", StatusPrijave.PRIMLJEN, false, null, false, true, true)));

        pravila.provjeri();
        pravila.provjeri();

        verify(notifikacije, times(1)).objavi(eq(NotifikacijaPravilaStudenata.BEZ_FOTOGRAFIJE), anyString(),
                anyString());
    }

    @Test
    void novaPorukaSeObjaviKadSePromijeniBroj() {
        when(studentService.getPregled(AG)).thenReturn(List.of(
                student(1, "Hasanović", StatusPrijave.PRIMLJEN, false, null, false, true, true)));
        pravila.provjeri();
        when(studentService.getPregled(AG)).thenReturn(List.of(
                student(1, "Hasanović", StatusPrijave.PRIMLJEN, false, null, false, true, true),
                student(2, "Mujkić", StatusPrijave.PRIMLJEN, false, null, false, true, true)));
        pravila.provjeri();

        verify(notifikacije).objavi(NotifikacijaPravilaStudenata.BEZ_FOTOGRAFIJE, "Fotografije",
                "2 primljena studenta bez fotografije: Hasanović Ime1, Mujkić Ime2.");
    }

    @Test
    void kadUslovPrestaneObavijestSeUklanjaJednom() {
        when(studentService.getPregled(AG)).thenReturn(List.of(
                student(1, "Hasanović", StatusPrijave.PRIMLJEN, false, null, false, true, true)));
        pravila.provjeri();
        // Prva provjera u sesiji ukloni ostatke iz prošle sesije za pravila koja ne važe.
        verify(notifikacije).ukloni(NotifikacijaPravilaStudenata.UVJERENJA);

        when(studentService.getPregled(AG)).thenReturn(List.of(primljen(1, "Hasanović")));
        pravila.provjeri();
        pravila.provjeri();

        verify(notifikacije, times(1)).ukloni(NotifikacijaPravilaStudenata.BEZ_FOTOGRAFIJE);
        verify(notifikacije, times(1)).ukloni(NotifikacijaPravilaStudenata.UVJERENJA);
    }

    @Test
    void bezAktivneGodineSveSeUklanja() {
        when(godinaDao.findAktivna()).thenReturn(Optional.empty());

        assertEquals(0, pravila.provjeri());

        verify(notifikacije).ukloni(NotifikacijaPravilaStudenata.LISTA_CEKANJA);
        verify(notifikacije).ukloni(NotifikacijaPravilaStudenata.BORAVAK);
        verify(notifikacije).ukloni(NotifikacijaPravilaStudenata.BEZ_FOTOGRAFIJE);
        verify(notifikacije).ukloni(NotifikacijaPravilaStudenata.UVJERENJA);
        verify(notifikacije, never()).objavi(anyString(), anyString(), anyString());
        verify(studentService, never()).getPregled(AG);
    }
}
