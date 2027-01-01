package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.model.BackupFajl;
import ba.sczenica.esekretar.model.TipBackupZapisa;
import ba.sczenica.esekretar.model.VrstaBackupa;
import ba.sczenica.esekretar.service.TestPomocnici.LazniProcesi;
import ba.sczenica.esekretar.service.TestPomocnici.PomicniSat;
import ba.sczenica.esekretar.service.TestPomocnici.Postavke;
import ba.sczenica.esekretar.util.SistemskiProcessRunner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BackupServiceTest {

    @TempDir Path tmp;
    private Postavke postavke;
    private LazniProcesi procesi;
    private PomicniSat sat;
    private BackupService servis;
    private TestPomocnici.Zapisi zapisi;

    @BeforeEach
    void pripremi() {
        postavke = new Postavke(tmp.resolve("backup"));
        procesi = new LazniProcesi();
        sat = new PomicniSat(LocalDateTime.of(2026, 11, 18, 8, 0, 42));
        zapisi = new TestPomocnici.Zapisi();
        servis = new BackupService(postavke, TestPomocnici.konekcija(), procesi, zapisi, () -> 5L, sat);
    }

    @Test
    void backupPraviFajlSVrstomUImenuIFolderomAkoNePostoji() throws Exception {
        BackupFajl b = servis.napraviBackup(VrstaBackupa.AUTOMATSKI);

        assertEquals("esekretar_2026-11-18_0800_auto.sql", b.imeFajla());
        assertEquals(LocalDateTime.of(2026, 11, 18, 8, 0), b.kreiran());
        assertEquals(TestPomocnici.ISPRAVAN_DUMP, Files.readString(b.putanja()));
        assertEquals(Files.size(b.putanja()), b.velicina());
    }

    @Test
    void lozinkaNijeUKomandnojLinijiAOpcijeSeBrisu() throws Exception {
        servis.napraviBackup(VrstaBackupa.RUCNI);

        List<String> komanda = procesi.komande.get(0);
        assertEquals("C:/MySQL/bin/mysqldump.exe".replace('/', java.io.File.separatorChar),
                Path.of(komanda.get(0)).toString());
        assertTrue(komanda.get(1).startsWith("--defaults-extra-file="), "opcije moraju biti prvi argument");
        assertTrue(komanda.stream().noneMatch(a -> a.contains("tajna")), "lozinka ne smije biti u argumentima");
        assertTrue(komanda.contains("--single-transaction"));
        assertTrue(komanda.contains("--hex-blob"), "fotografije (NFR-08)");
        assertEquals("esekretar", komanda.get(komanda.size() - 1));
        assertTrue(procesi.sadrzajOpcija.get(0).contains("password=\"tajna\\\"lozinka\""));

        Path opcije = Path.of(komanda.get(1).substring("--defaults-extra-file=".length()));
        assertFalse(Files.exists(opcije), "privremeni fajl s lozinkom mora biti obrisan");
    }

    @Test
    void neuspjeliDumpNeOstavljaFajl() throws Exception {
        procesi.kodDump = 2;

        BackupException e = assertThrows(BackupException.class, () -> servis.napraviBackup(VrstaBackupa.RUCNI));

        assertTrue(e.getMessage().contains("Access denied"));
        assertEquals(0, brojFajlova());
    }

    @Test
    void pogresnaPutanjaDoMysqldumpDajeJasnuPoruku() throws Exception {
        postavke.mysqldump = tmp.resolve("nema").resolve("mysqldump.exe");
        servis = new BackupService(postavke, TestPomocnici.konekcija(), new SistemskiProcessRunner(), zapisi,
                () -> 5L, sat);

        BackupException e = assertThrows(BackupException.class, () -> servis.napraviBackup(VrstaBackupa.RUCNI));

        assertEquals("Program mysqldump se ne može pokrenuti: " + postavke.mysqldump
                + ". Provjerite „Putanja mysqldump“ u Postavkama.", e.getMessage());
        assertEquals(0, brojFajlova());
        assertEquals(1, zapisi.lista.size());
        assertFalse(zapisi.lista.get(0).uspjesno());
        assertEquals(e.getMessage(), zapisi.lista.get(0).poruka());
    }

    @Test
    void nepotpunDumpSeOdbacuje() throws Exception {
        procesi.dump = "-- MySQL dump 10.13\nCREATE TABLE soba (id BIGINT);\n";

        BackupException e = assertThrows(BackupException.class, () -> servis.napraviBackup(VrstaBackupa.RUCNI));

        assertTrue(e.getMessage().contains("nepotpun"));
        assertEquals(0, brojFajlova());
    }

    @Test
    void dvaBackupaUIstojMinutiDobijajuRazlicitaImena() throws Exception {
        BackupFajl prvi = servis.napraviBackup(VrstaBackupa.RUCNI);
        BackupFajl drugi = servis.napraviBackup(VrstaBackupa.RUCNI);

        assertEquals("esekretar_2026-11-18_0800_rucno.sql", prvi.imeFajla());
        assertEquals("esekretar_2026-11-18_0800_rucno_2.sql", drugi.imeFajla());
    }

    @Test
    void listaJeSortiranaOdNajnovijegIIgnoriseDrugeFajlove() throws Exception {
        servis.napraviBackup(VrstaBackupa.AUTOMATSKI);
        sat.pomjeri(Duration.ofDays(7));
        servis.napraviBackup(VrstaBackupa.RUCNI);
        Files.writeString(postavke.folder.resolve("biljeske.txt"), "x");
        Files.writeString(postavke.folder.resolve("esekretar_2026-11-05_1432.sql"), TestPomocnici.ISPRAVAN_DUMP);

        List<BackupFajl> lista = servis.listaBackupa();

        assertEquals(List.of(
                "esekretar_2026-11-25_0800_rucno.sql",
                "esekretar_2026-11-18_0800_auto.sql",
                "esekretar_2026-11-05_1432.sql"), lista.stream().map(BackupFajl::imeFajla).toList());
        assertEquals(LocalDateTime.of(2026, 12, 2, 8, 0), servis.sljedeciAutomatski().orElseThrow());
    }

    @Test
    void fajlIzBuducnostiNijePosljednjiBackup() throws Exception {
        servis.napraviBackup(VrstaBackupa.AUTOMATSKI);
        Files.writeString(postavke.folder.resolve("esekretar_2027-03-01_1000_rucno.sql"), TestPomocnici.ISPRAVAN_DUMP);

        assertEquals("esekretar_2027-03-01_1000_rucno.sql", servis.listaBackupa().get(0).imeFajla(),
                "fajl ostaje u listi");
        assertEquals("esekretar_2026-11-18_0800_auto.sql", servis.posljednjiBackup().orElseThrow().imeFajla());
        assertEquals(LocalDateTime.of(2026, 11, 25, 8, 0), servis.sljedeciAutomatski().orElseThrow());
    }

    @Test
    void samoFajloviIzBuducnostiZnaceDaBackupNePostoji() throws Exception {
        Files.createDirectories(postavke.folder);
        Files.writeString(postavke.folder.resolve("esekretar_2027-03-01_1000_auto.sql"), TestPomocnici.ISPRAVAN_DUMP);

        assertTrue(servis.posljednjiBackup().isEmpty());
        assertTrue(servis.sljedeciAutomatski().isEmpty());
    }

    @Test
    void listaJePraznaAkoFolderNePostoji() throws Exception {
        assertTrue(servis.listaBackupa().isEmpty());
        assertTrue(servis.sljedeciAutomatski().isEmpty());
    }

    @Test
    void restoreBezIspravnePotvrdeNistaNePokrece() throws Exception {
        BackupFajl b = servis.napraviBackup(VrstaBackupa.RUCNI);
        procesi.komande.clear();

        assertThrows(BackupException.class, () -> servis.vratiBackup(b, "vrati"));
        assertThrows(BackupException.class, () -> servis.vratiBackup(b, ""));
        assertThrows(BackupException.class, () -> servis.vratiBackup(b, null));

        assertTrue(procesi.komande.isEmpty());
    }

    @Test
    void restorePrvoPraviSigurnosniBackupPaPokreceMysqlIzIstogFoldera() throws Exception {
        BackupFajl b = servis.napraviBackup(VrstaBackupa.RUCNI);
        sat.pomjeri(Duration.ofMinutes(5));
        procesi.komande.clear();
        procesi.ulazi.clear();

        BackupFajl sigurnosni = servis.vratiBackup(b, " VRATI ");

        assertEquals(VrstaBackupa.PRIJE_VRACANJA, sigurnosni.vrsta());
        assertEquals("esekretar_2026-11-18_0805_prije-vracanja.sql", sigurnosni.imeFajla());
        assertEquals(2, procesi.komande.size());
        assertTrue(procesi.komande.get(0).get(0).endsWith("mysqldump.exe"));
        List<String> mysql = procesi.komande.get(1);
        assertEquals(Path.of("C:/MySQL/bin/mysql.exe").toString(), mysql.get(0));
        assertTrue(mysql.stream().noneMatch(a -> a.contains("tajna")));
        assertEquals(b.putanja(), procesi.ulazi.get(1));
    }

    @Test
    void neuspjeliRestoreVracaSigurnosniBackup() throws Exception {
        BackupFajl b = servis.napraviBackup(VrstaBackupa.RUCNI);
        procesi.komande.clear();
        procesi.ulazi.clear();
        procesi.kodoviMysql.addAll(List.of(1, 0));

        BackupException e = assertThrows(BackupException.class, () -> servis.vratiBackup(b, "VRATI"));

        assertTrue(e.getMessage().contains("vraćena na stanje prije"));
        assertEquals(3, procesi.komande.size());
        Path sigurnosni = procesi.komande.size() == 3 ? procesi.ulazi.get(2) : null;
        assertTrue(sigurnosni.getFileName().toString().contains("prije-vracanja"));
    }

    @Test
    void restoreOdbijaFajlKojiNijeDump() throws Exception {
        Files.createDirectories(postavke.folder);
        Path los = postavke.folder.resolve("esekretar_2026-11-01_1000_rucno.sql");
        Files.writeString(los, "nije dump");
        BackupFajl b = BackupFajl.izImena(los, Files.size(los)).orElseThrow();

        BackupException e = assertThrows(BackupException.class, () -> servis.vratiBackup(b, "VRATI"));

        assertTrue(e.getMessage().contains("nije mysqldump"));
        assertTrue(procesi.komande.isEmpty());
    }

    @Test
    void mysqlPutanjaBezFolderaIBezExe() {
        postavke.mysqldump = Path.of("mysqldump");
        assertEquals(Path.of("mysql"), servis.mysqlPutanja());

        postavke.mysqldump = Path.of("/usr/bin/mysqldump");
        assertEquals(Path.of("/usr/bin/mysql"), servis.mysqlPutanja());
    }

    @Test
    void istovremeniBackupNijeDozvoljen() throws Exception {
        AtomicReference<Exception> unutra = new AtomicReference<>();
        procesi.tokomPokretanja = () -> {
            procesi.tokomPokretanja = () -> { };
            Thread t = new Thread(() -> {
                try {
                    servis.napraviBackup(VrstaBackupa.RUCNI);
                } catch (Exception e) {
                    unutra.set(e);
                }
            });
            t.start();
            try {
                t.join();
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        };

        servis.napraviBackup(VrstaBackupa.RUCNI);

        assertTrue(unutra.get() instanceof BackupException);
        assertTrue(unutra.get().getMessage().contains("već u toku"));
    }

    @Test
    void historijaSeBiljeziUBackupZapis() throws Exception {
        BackupFajl rucni = servis.napraviBackup(VrstaBackupa.RUCNI);
        servis.napraviBackup(VrstaBackupa.AUTOMATSKI);
        servis.napraviBackup(VrstaBackupa.PRIJE_UVOZA);
        procesi.kodDump = 2;
        assertThrows(BackupException.class, () -> servis.napraviBackup(VrstaBackupa.RUCNI));
        procesi.kodDump = 0;
        servis.vratiBackup(rucni, "VRATI");

        List<TestPomocnici.Zapis> z = zapisi.lista;
        assertEquals(5, z.size());
        assertEquals(new TestPomocnici.Zapis(TipBackupZapisa.RUCNI, rucni.putanja().toString(),
                rucni.velicina(), true, "ručno", 5L), z.get(0));
        assertEquals(TipBackupZapisa.AUTOMATSKI, z.get(1).tip());
        assertEquals(null, z.get(1).korisnik(), "automatski backup nema korisnika");
        assertEquals(TipBackupZapisa.RUCNI, z.get(2).tip());
        assertEquals("ručno (prije uvoza)", z.get(2).poruka());
        assertFalse(z.get(3).uspjesno());
        assertTrue(z.get(3).poruka().contains("Access denied"));
        assertEquals(TipBackupZapisa.RESTORE, z.get(4).tip());
        assertTrue(z.get(4).uspjesno());
        assertTrue(z.get(4).poruka().contains("prije-vracanja"));
    }

    @Test
    void greskaPriUpisuHistorijeNeRusiBackup() throws Exception {
        zapisi.padni = true;
        assertEquals(VrstaBackupa.RUCNI, servis.napraviBackup(VrstaBackupa.RUCNI).vrsta());
    }

    private long brojFajlova() throws Exception {
        if (!Files.exists(postavke.folder)) {
            return 0;
        }
        try (Stream<Path> s = Files.list(postavke.folder)) {
            return s.count();
        }
    }
}
