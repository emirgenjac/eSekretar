package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.model.VrstaBackupa;
import ba.sczenica.esekretar.service.TestPomocnici.LazniProcesi;
import ba.sczenica.esekretar.service.TestPomocnici.Notifikacije;
import ba.sczenica.esekretar.service.TestPomocnici.PomicniSat;
import ba.sczenica.esekretar.service.TestPomocnici.Postavke;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutomatskiBackupTest {

    @TempDir Path tmp;
    private Postavke postavke;
    private LazniProcesi procesi;
    private PomicniSat sat;
    private Notifikacije notifikacije;
    private BackupService servis;
    private AutomatskiBackup automatski;

    @BeforeEach
    void pripremi() {
        postavke = new Postavke(tmp);
        procesi = new LazniProcesi();
        sat = new PomicniSat(LocalDateTime.of(2026, 11, 18, 8, 0));
        notifikacije = new Notifikacije();
        servis = TestPomocnici.servis(postavke, procesi, sat);
        BackupNotifikacijaPravilo pravilo = new BackupNotifikacijaPravilo(servis, postavke, notifikacije, sat);
        automatski = new AutomatskiBackup(servis, postavke, pravilo, notifikacije, sat);
    }

    @Test
    void prviPutUvijekPraviBackup() throws Exception {
        assertEquals(VrstaBackupa.AUTOMATSKI, automatski.provjeri().orElseThrow().vrsta());
        assertTrue(notifikacije.aktivne.isEmpty());
    }

    @Test
    void neRadiNistaPrijeIstekaIntervala() throws Exception {
        automatski.provjeri();
        sat.pomjeri(Duration.ofDays(7).minusMinutes(1));

        assertTrue(automatski.provjeri().isEmpty());
        assertEquals(1, procesi.komande.size());
    }

    @Test
    void praviBackupKadIstekneIntervalIzPostavki() throws Exception {
        automatski.provjeri();
        postavke.interval = 3;
        sat.pomjeri(Duration.ofDays(3));

        assertTrue(automatski.provjeri().isPresent());
    }

    @Test
    void rucniBackupPomjeraSljedeciAutomatski() throws Exception {
        automatski.provjeri();
        sat.pomjeri(Duration.ofDays(5));
        servis.napraviBackup(VrstaBackupa.RUCNI);
        sat.pomjeri(Duration.ofDays(3));

        assertTrue(automatski.provjeri().isEmpty());
    }

    @Test
    void fajlIzBuducnostiNeZaustavljaAutomatskiBackup() throws Exception {
        automatski.provjeri();
        Files.writeString(postavke.folder.resolve("esekretar_2027-03-01_1000_rucno.sql"), TestPomocnici.ISPRAVAN_DUMP);
        sat.pomjeri(Duration.ofDays(7));

        assertTrue(automatski.provjeri().isPresent());
        assertFalse(notifikacije.aktivne.containsKey(BackupNotifikacijaPravilo.KLJUC));
    }

    @Test
    void greskaSePrijavljujeNotifikacijomIUklanjaNakonUspjeha() throws Exception {
        procesi.kodDump = 2;
        assertThrows(BackupException.class, automatski::provjeri);
        assertTrue(notifikacije.aktivne.containsKey(AutomatskiBackup.KLJUC_GRESKE));
        assertTrue(notifikacije.aktivne.containsKey(BackupNotifikacijaPravilo.KLJUC));

        procesi.kodDump = 0;
        automatski.provjeri();
        assertFalse(notifikacije.aktivne.containsKey(AutomatskiBackup.KLJUC_GRESKE));
        assertFalse(notifikacije.aktivne.containsKey(BackupNotifikacijaPravilo.KLJUC));
    }

    @Test
    void bezPostavkiNePraviBackupAliObjavljujeDaNijePodesen() throws Exception {
        postavke.folder = null;
        postavke.mysqldump = null;

        assertTrue(automatski.provjeri().isEmpty());
        assertTrue(procesi.komande.isEmpty());
        assertTrue(notifikacije.aktivne.get(BackupNotifikacijaPravilo.KLJUC).contains("nije podešen"));

        postavke.folder = tmp;
        postavke.mysqldump = Path.of("C:/MySQL/bin/mysqldump.exe");
        assertTrue(automatski.provjeri().isPresent());
        assertFalse(notifikacije.aktivne.containsKey(BackupNotifikacijaPravilo.KLJUC));
    }

    @Test
    void pokreniIZaustaviSuSigurniZaPonavljanje() {
        automatski.pokreni();
        automatski.pokreni();
        automatski.zaustavi();
        automatski.zaustavi();
    }
}
