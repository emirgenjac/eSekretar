package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.dao.IzvjestajDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Boravak;
import ba.sczenica.esekretar.model.IzvjestajRed;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.NedostajuciPodaci;
import ba.sczenica.esekretar.model.ObuhvatIzvjestaja;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.SobeSazetak;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StanarSobe;
import ba.sczenica.esekretar.model.StanjeSmjestaja;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.model.Uplata;
import ba.sczenica.esekretar.model.VrstaIzvjestaja;
import ba.sczenica.esekretar.report.Exporter;
import ba.sczenica.esekretar.report.FormatIzvoza;
import ba.sczenica.esekretar.report.IzvozException;
import ba.sczenica.esekretar.report.TableData;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** N-05: sadržaj predefinisanih izvještaja (FR-15) i snimanje fajla. */
class IzvjestajServiceTest {

    static final long AG_ID = 5L;
    static final LocalDate DAN = LocalDate.of(2026, 11, 18);
    static final BigDecimal CIJENA = new BigDecimal("165.00");

    @TempDir
    Path folder;

    IzvjestajDao dao = mock(IzvjestajDao.class);
    SobaService sobe = mock(SobaService.class);
    UplataService uplate = mock(UplataService.class);
    AkademskaGodina ag;
    List<IzvjestajRed> redovi = new ArrayList<>();
    IzvjestajService servis;

    @BeforeEach
    void setUp() {
        ag = new AkademskaGodina("2026/2027", LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 15));
        ag.setId(AG_ID);
        AkademskaGodinaDao godine = mock(AkademskaGodinaDao.class);
        when(godine.findById(AG_ID)).thenReturn(Optional.of(ag));
        when(dao.findByGodina(AG_ID)).thenReturn(redovi);
        PostavkeService postavke = mock(PostavkeService.class);
        when(postavke.ucitaj()).thenReturn(new PostavkeService.PostavkeEkran("JU Studentski centar Zenica",
                "Crkvice 50, Zenica", null, null, 0, 0));
        servis = new IzvjestajService(dao, godine, sobe, uplate, postavke,
                Clock.fixed(DAN.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault()));
    }

    private IzvjestajRed red(long id, String prezime, StatusPrijave status, StanjeSmjestaja stanje,
                             boolean strani, BigDecimal bodovi) {
        return new IzvjestajRed(id, id * 10, status, stanje, "Ime" + id, prezime, "Otac", strani ? null : "ZDK",
                strani ? null : "Zeničko-dobojski", "Zenica", "Ulica 1", id % 2 == 0 ? Spol.Z : Spol.M,
                strani ? null : "01010041700" + id, strani, strani ? "Turska" : null, strani ? "U12345" : null,
                "09-130-" + id + "/26", "Politehnički fakultet", "I", 4, 2026, DAN.minusDays(60), "26" + id, bodovi,
                stanje == StanjeSmjestaja.BEZ_SMJESTAJA ? null : "10" + id, 1,
                stanje == StanjeSmjestaja.BEZ_SMJESTAJA ? null : LocalDate.of(2026, 10, 5),
                stanje == StanjeSmjestaja.RAZDUZEN ? LocalDate.of(2026, 11, 12) : null);
    }

    /** TC-FR15-06: polja koja fale, u formatu iz D-07 §6; strani se ne provjeravaju (nisu na spisku). */
    @Test
    void nedostajuciPodaciZaMinistarstvo() {
        IzvjestajRed pun = red(1, "Alić", StatusPrijave.PRIMLJEN, StanjeSmjestaja.AKTIVAN, false, null);
        IzvjestajRed bezAdrese = new IzvjestajRed(2L, 20L, StatusPrijave.PRIMLJEN, StanjeSmjestaja.AKTIVAN, "Tarik",
                "Kovačević", "Edin", "ZDK", "Zeničko-dobojski", "Kakanj", " ", Spol.M, "0911003194321", false, null,
                null, "09-130-820-312/26", "Politehnički fakultet", "III", 4, null, DAN, null, null, "19", 1, DAN,
                null);
        redovi.addAll(List.of(pun, bezAdrese,
                red(3, "Strani", StatusPrijave.PRIMLJEN, StanjeSmjestaja.AKTIVAN, true, null)));

        List<NedostajuciPodaci> fale = servis.nedostajuciPodaciZaMinistarstvo(AG_ID, ObuhvatIzvjestaja.AKTIVNI);

        assertEquals(1, fale.size());
        assertEquals(20L, fale.getFirst().studentId());
        assertEquals("Kovačević (Edin) Tarik: adresa, godina upisa", fale.getFirst().opis());

        // "Izvezi svejedno": prazno ostaje prazno, bez crtice i "null".
        TableData t = servis.generisi(VrstaIzvjestaja.MINISTARSTVO, AG_ID);
        TableData.Red r = t.redovi().get(1);
        assertNull(r.celija(5));
        assertNull(r.celija(9));
        assertEquals("0911003194321", r.celija(11));
    }

    @Test
    void listaCekanjaPoBodovima() {
        redovi.addAll(List.of(
                red(1, "Alić", StatusPrijave.LISTA_CEKANJA, StanjeSmjestaja.BEZ_SMJESTAJA, false, new BigDecimal("12.5")),
                red(2, "Begić", StatusPrijave.LISTA_CEKANJA, StanjeSmjestaja.BEZ_SMJESTAJA, false, null),
                red(3, "Cerić", StatusPrijave.PRIMLJEN, StanjeSmjestaja.AKTIVAN, false, null),
                red(4, "Čolić", StatusPrijave.LISTA_CEKANJA, StanjeSmjestaja.BEZ_SMJESTAJA, false, new BigDecimal("40")),
                red(5, "Ćatić", StatusPrijave.LISTA_CEKANJA, StanjeSmjestaja.BEZ_SMJESTAJA, false, new BigDecimal("12.5"))));

        TableData t = servis.generisi(VrstaIzvjestaja.LISTA_CEKANJA, AG_ID);

        assertEquals(List.of("Čolić", "Alić", "Ćatić", "Begić"),
                t.redovi().stream().map(r -> ((String) r.celija(1)).split(" ")[0]).toList());
        assertEquals(1, t.redovi().getFirst().celija(0));
        assertEquals("Ukupno na listi čekanja: 4", t.ukupno());
        assertEquals("Lista_cekanja_2026-2027_2026-11-18", t.nazivFajla());
    }

    @Test
    void smjesteniIStraniPoObuhvatu() {
        redovi.addAll(List.of(
                red(1, "Alić", StatusPrijave.PRIMLJEN, StanjeSmjestaja.AKTIVAN, false, null),
                red(2, "Begić", StatusPrijave.ISELJEN, StanjeSmjestaja.RAZDUZEN, false, null),
                red(3, "Strani", StatusPrijave.PRIMLJEN, StanjeSmjestaja.AKTIVAN, true, null),
                red(4, "Čekić", StatusPrijave.PRIJAVLJEN, StanjeSmjestaja.BEZ_SMJESTAJA, false, null)));

        TableData aktivni = servis.generisi(VrstaIzvjestaja.SMJESTENI, AG_ID, ObuhvatIzvjestaja.AKTIVNI);
        TableData svi = servis.generisi(VrstaIzvjestaja.SMJESTENI, AG_ID, ObuhvatIzvjestaja.SVI);
        TableData strani = servis.generisi(VrstaIzvjestaja.STRANI, AG_ID, ObuhvatIzvjestaja.AKTIVNI);

        assertEquals(2, aktivni.redovi().size());
        assertEquals("Turska", aktivni.redovi().get(1).celija(6));
        assertEquals(3, svi.redovi().size());
        assertEquals(svi.kolone().size(), aktivni.kolone().size() + 1, "Svi imaju i kolonu Razdužen");
        assertEquals(LocalDate.of(2026, 11, 12), svi.redovi().get(1).celija(9));
        assertEquals(1, strani.redovi().size());
        assertEquals("U12345", strani.redovi().getFirst().celija(3));
        assertEquals("Akademska 2026/2027. godina · stanje na dan 18.11.2026.", aktivni.podnaslov());
        assertEquals("JU Studentski centar Zenica", aktivni.ustanova());
        assertFalse(aktivni.sluzbeni());
    }

    @Test
    void sobeSaStanarimaIZbirom() {
        Soba s1 = new Soba(1L, "101", 1, 3, TipSobe.MUSKA, StatusSobe.AKTIVNA, null);
        Soba s2 = new Soba(2L, "102", 1, 2, TipSobe.ZENSKA, StatusSobe.RENOVIRANJE, null);
        when(sobe.getPopunjenost()).thenReturn(List.of(new PopunjenostSobe(s1, 2), new PopunjenostSobe(s2, 0)));
        when(sobe.getStanari(1L)).thenReturn(List.of(
                new StanarSobe(1L, 1L, "Amar", "Hodžić", "Senad", DAN, null, null, null),
                new StanarSobe(2L, 2L, "Tarik", "Alić", null, DAN, null, null, null),
                new StanarSobe(3L, 3L, "Stari", "Stanar", null, DAN, DAN, null, null)));
        when(sobe.getStanari(2L)).thenReturn(List.of());

        TableData t = servis.generisi(VrstaIzvjestaja.SOBE, null);

        assertEquals(2, t.redovi().size());
        assertEquals("Hodžić (Senad) Amar; Alić Tarik", t.redovi().getFirst().celija(7));
        assertEquals(1, t.redovi().getFirst().celija(5));
        assertEquals("renoviranje", t.redovi().get(1).celija(6));
        assertEquals("Ukupno soba: 2 · mjesta: 3 · zauzeto: 2 · slobodno: 1 · popunjenost: 66,7 %", t.ukupno());
        assertEquals("Sobe_2026-11-18", t.nazivFajla());
    }

    @Test
    void uplateSaZbirnimRedom() {
        KarticaUplata placa = ObracunUplata.obracunaj(ag, CIJENA,
                List.of(new Boravak(1L, "Alić", "Amar", null, "101", LocalDate.of(2026, 10, 5), null)),
                List.of(new Uplata(1L, 10, CIJENA, DAN)), DAN);
        KarticaUplata razduzen = ObracunUplata.obracunaj(ag, CIJENA,
                List.of(new Boravak(2L, "Begić", "Lejla", null, "102", LocalDate.of(2026, 10, 1),
                        LocalDate.of(2026, 10, 20))), List.of(), DAN);
        when(uplate.getMatrica(AG_ID, DAN)).thenReturn(List.of(placa, razduzen));

        TableData aktivni = servis.generisi(VrstaIzvjestaja.UPLATE, AG_ID, ObuhvatIzvjestaja.AKTIVNI);
        TableData svi = servis.generisi(VrstaIzvjestaja.UPLATE, AG_ID, ObuhvatIzvjestaja.SVI);

        // R.br., student, soba, 10 mjeseci (X..VII), uplaćeno, dug
        assertEquals(15, aktivni.kolone().size());
        assertEquals("X", aktivni.kolone().get(3).naslov());
        assertEquals("VII", aktivni.kolone().get(12).naslov());
        assertEquals(2, aktivni.redovi().size(), "jedan student + Ukupno");
        assertEquals(CIJENA, aktivni.redovi().getFirst().celija(3));
        assertNull(aktivni.redovi().getFirst().celija(4), "XI nije plaćen");
        assertEquals(new BigDecimal("165.00"), aktivni.redovi().getFirst().celija(14));
        assertTrue(aktivni.redovi().get(1).istaknut());
        assertEquals("Begić Lejla (razdužen)", svi.redovi().get(1).celija(1));
        assertEquals("Ukupno studenata: 2 · dužnika: 2 · ukupan dug: 330,00 KM", svi.ukupno());
    }

    @Test
    void statistika() {
        redovi.addAll(List.of(
                red(1, "Alić", StatusPrijave.PRIMLJEN, StanjeSmjestaja.AKTIVAN, false, null),
                red(2, "Begić", StatusPrijave.PRIMLJEN, StanjeSmjestaja.AKTIVAN, false, null),
                red(3, "Cerić", StatusPrijave.LISTA_CEKANJA, StanjeSmjestaja.BEZ_SMJESTAJA, false, null)));
        when(sobe.getPopunjenost()).thenReturn(List.of());
        when(sobe.getSazetak(any())).thenReturn(new SobeSazetak(10, 2, 3, 5));
        when(uplate.getMatrica(AG_ID, DAN)).thenThrow(new PoslovnoPraviloException("Nema cijene."));

        TableData t = servis.generisi(VrstaIzvjestaja.STATISTIKA, AG_ID);

        assertFalse(t.polozeno());
        assertTrue(t.redovi().stream().anyMatch(r -> "   lista čekanja".equals(r.celija(0))
                && Long.valueOf(1).equals(r.celija(1)) && "33,3 %".equals(r.celija(2))));
        assertTrue(t.redovi().stream().anyMatch(r -> "   Zeničko-dobojski".equals(r.celija(0))
                && Long.valueOf(2).equals(r.celija(1))));
        assertTrue(t.redovi().stream().anyMatch(r -> "   zauzeto".equals(r.celija(0)) && "20 %".equals(r.celija(2))));
        assertTrue(t.redovi().stream().anyMatch(r -> "Uplate: Nema cijene.".equals(r.celija(0))));
    }

    @Test
    void bezGodineNemaIzvjestaja() {
        assertThrows(PoslovnoPraviloException.class, () -> servis.generisi(VrstaIzvjestaja.SMJESTENI, null));
        assertThrows(PoslovnoPraviloException.class, () -> servis.generisi(VrstaIzvjestaja.SMJESTENI, 99L));
    }

    @Test
    void izvozPisePrekoPostojecegFajlaIBrisePrivremeni() throws IOException {
        redovi.add(red(1, "Alić", StatusPrijave.PRIMLJEN, StanjeSmjestaja.AKTIVAN, false, null));
        Path fajl = folder.resolve("spisak.xlsx");
        Files.writeString(fajl, "stari sadržaj");

        servis.izvezi(servis.generisi(VrstaIzvjestaja.SMJESTENI, AG_ID), FormatIzvoza.XLSX, fajl);

        assertTrue(Files.size(fajl) > 1000);
        try (var lista = Files.list(folder)) {
            assertEquals(List.of(fajl), lista.toList());
        }
    }

    @Test
    void greskaPriIzvozuNeOstavljaPolaFajla() throws IOException {
        Exporter puca = (podaci, izlaz) -> {
            izlaz.write(1);
            throw new IOException("disk pun");
        };
        IzvjestajService s = new IzvjestajService(dao, mock(AkademskaGodinaDao.class), sobe, uplate,
                mock(PostavkeService.class), Clock.systemDefaultZone(), puca, puca);
        TableData t = TableData.builder("T").datum(DAN)
                .kolona(ba.sczenica.esekretar.report.Kolona.tekst("A", 5))
                .kolona(ba.sczenica.esekretar.report.Kolona.tekst("B", 5)).build();

        IzvozException e = assertThrows(IzvozException.class,
                () -> s.izvezi(t, FormatIzvoza.PDF, folder.resolve("x.pdf")));
        assertTrue(e.getMessage().contains("disk pun"));
        try (var lista = Files.list(folder)) {
            assertEquals(0, lista.count());
        }
    }

    @Test
    void procenti() {
        assertEquals("66,7 %", IzvjestajService.procenat(2, 3));
        assertNull(IzvjestajService.procenat(1, 0));
    }
}
