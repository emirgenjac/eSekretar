package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.model.VrstaBackupa;
import ba.sczenica.esekretar.service.TestPomocnici.Notifikacije;
import ba.sczenica.esekretar.service.TestPomocnici.PomicniSat;
import ba.sczenica.esekretar.service.TestPomocnici.Postavke;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BackupNotifikacijaPraviloTest {

    @TempDir Path tmp;
    private Postavke postavke;
    private PomicniSat sat;
    private Notifikacije notifikacije;
    private BackupService servis;
    private BackupNotifikacijaPravilo pravilo;

    @BeforeEach
    void pripremi() {
        postavke = new Postavke(tmp);
        sat = new PomicniSat(LocalDateTime.of(2026, 11, 18, 8, 0));
        notifikacije = new Notifikacije();
        servis = TestPomocnici.servis(postavke, new TestPomocnici.LazniProcesi(), sat);
        pravilo = new BackupNotifikacijaPravilo(servis, postavke, notifikacije, sat);
    }

    @Test
    void upozoravaKadNemaBackupa() throws Exception {
        assertTrue(pravilo.provjeri());
        assertTrue(notifikacije.aktivne.get(BackupNotifikacijaPravilo.KLJUC).contains("nijedan"));
    }

    @Test
    void bezUpozorenjaPrijeNDanaAUpozorenjeNakon() throws Exception {
        servis.napraviBackup(VrstaBackupa.RUCNI);
        sat.pomjeri(Duration.ofDays(6).plusHours(23));
        assertFalse(pravilo.provjeri());
        assertTrue(notifikacije.aktivne.isEmpty());

        sat.pomjeri(Duration.ofHours(1));
        assertTrue(pravilo.provjeri());
        assertTrue(notifikacije.aktivne.get(BackupNotifikacijaPravilo.KLJUC).contains("7 dana"));
    }

    /** BUGOVI.md 26: provjera svakih sat vremena s istom porukom ne pravi novu obavijest ni toast. */
    @Test
    void istoUpozorenjeSeNeObjavljujeSvakogSata() throws Exception {
        pravilo.provjeri();
        sat.pomjeri(Duration.ofHours(1));
        pravilo.provjeri();
        sat.pomjeri(Duration.ofHours(1));
        pravilo.provjeri();

        assertEquals(1, notifikacije.brojObjava);
    }

    /** BUGOVI.md 26: vraćena baza sadrži staro upozorenje; mora se ukloniti iako je već bilo uklonjeno. */
    @Test
    void poslijeVracanjaBazeUklanjaStaroUpozorenje() throws Exception {
        AutomatskiBackup automatski = new AutomatskiBackup(servis, postavke, pravilo, notifikacije, sat);
        servis.napraviBackup(VrstaBackupa.RUCNI);
        automatski.osvjeziUpozorenje();
        notifikacije.aktivne.put(BackupNotifikacijaPravilo.KLJUC, "Upozorenje iz vraćene baze");

        automatski.poslijeVracanja();

        assertTrue(notifikacije.aktivne.isEmpty());
    }

    @Test
    void noviBackupUklanjaUpozorenje() throws Exception {
        pravilo.provjeri();
        servis.napraviBackup(VrstaBackupa.RUCNI);

        assertFalse(pravilo.provjeri());
        assertTrue(notifikacije.aktivne.isEmpty());
    }

    @Test
    void brojDanaSeCitaIzPostavki() throws Exception {
        servis.napraviBackup(VrstaBackupa.RUCNI);
        postavke.upozorenje = 2;
        sat.pomjeri(Duration.ofDays(2));

        assertTrue(pravilo.provjeri());
    }

    @Test
    void upozoravaKadFolderBackupaNijePostavljen() throws Exception {
        postavke.folder = null;

        assertTrue(pravilo.provjeri());
        String poruka = notifikacije.aktivne.get(BackupNotifikacijaPravilo.KLJUC);
        assertTrue(poruka.contains("nije podešen"));
        assertTrue(poruka.contains("Folder backupa"));
    }

    @Test
    void upozoravaKadMysqldumpNijePostavljen() throws Exception {
        postavke.mysqldump = null;

        assertTrue(pravilo.provjeri());
        assertTrue(notifikacije.aktivne.get(BackupNotifikacijaPravilo.KLJUC).contains("mysqldump"));
    }
}
