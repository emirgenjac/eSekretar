package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.model.BackupFajl;
import ba.sczenica.esekretar.model.VrstaBackupa;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Automatski backup (FR-19): provjera ubrzo nakon pokretanja aplikacije i zatim svakih sat vremena.
 * Ako je posljednji backup stariji od intervala iz Postavki, pravi novi u pozadini.
 * Poslije svake provjere osvježava i NOT pravilo za stari backup.
 *
 * <p>Pokreće se iz App pri startu ({@link #pokreni()}), a zaustavlja pri izlazu ({@link #zaustavi()}).</p>
 */
public class AutomatskiBackup implements AutoCloseable {

    private static final System.Logger LOG = System.getLogger(AutomatskiBackup.class.getName());
    static final Duration POCETNO_CEKANJE = Duration.ofMinutes(1);
    static final Duration PERIOD_PROVJERE = Duration.ofHours(1);
    static final String KLJUC_GRESKE = "BACKUP_GRESKA";

    private final BackupService backupService;
    private final BackupPostavke postavke;
    private final BackupNotifikacijaPravilo pravilo;
    private final ObjavaBezPonavljanja notifikacije;
    private final Clock sat;
    private ScheduledExecutorService izvrsilac;

    public AutomatskiBackup(BackupService backupService, BackupPostavke postavke,
                            BackupNotifikacijaPravilo pravilo, NotifikacijaObjava notifikacije, Clock sat) {
        this.backupService = Objects.requireNonNull(backupService);
        this.postavke = Objects.requireNonNull(postavke);
        this.pravilo = Objects.requireNonNull(pravilo);
        this.notifikacije = new ObjavaBezPonavljanja(notifikacije);
        this.sat = Objects.requireNonNull(sat);
    }

    public synchronized void pokreni() {
        if (izvrsilac != null) {
            return;
        }
        izvrsilac = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "automatski-backup");
            t.setDaemon(true);
            return t;
        });
        izvrsilac.scheduleWithFixedDelay(this::provjeriSigurno,
                POCETNO_CEKANJE.toSeconds(), PERIOD_PROVJERE.toSeconds(), TimeUnit.SECONDS);
    }

    public synchronized void zaustavi() {
        if (izvrsilac != null) {
            izvrsilac.shutdownNow();
            izvrsilac = null;
        }
    }

    @Override
    public void close() {
        zaustavi();
    }

    /** Je li automatski backup na redu. */
    boolean potreban() throws BackupException {
        Optional<BackupFajl> posljednji = backupService.posljednjiBackup();
        if (posljednji.isEmpty()) {
            return true;
        }
        LocalDateTime rok = posljednji.get().kreiran().plusDays(postavke.intervalDana());
        return !LocalDateTime.now(sat).isBefore(rok);
    }

    /** Jedna provjera; vraća napravljeni backup ako ga je bilo. */
    Optional<BackupFajl> provjeri() throws BackupException {
        Optional<BackupFajl> napravljen = Optional.empty();
        try {
            Optional<String> nepodeseno = postavke.nepodeseno();
            if (nepodeseno.isPresent()) {
                // Nema foldera ili mysqldump; obavijest o tome objavljuje NOT pravilo u finally.
                LOG.log(System.Logger.Level.WARNING, "Automatski backup preskočen: " + nepodeseno.get());
                return napravljen;
            }
            if (potreban()) {
                napravljen = Optional.of(backupService.napraviBackup(VrstaBackupa.AUTOMATSKI));
                notifikacije.ukloni(KLJUC_GRESKE);
            }
        } catch (BackupException e) {
            notifikacije.objavi(KLJUC_GRESKE, "Backup", "Automatski backup nije uspio: " + e.getMessage());
            throw e;
        } finally {
            osvjeziPravilo();
        }
        return napravljen;
    }

    /**
     * Odmah osvježi upozorenje o backupu, npr. poslije ručnog backupa, da ne ostane do sljedeće
     * provjere za sat vremena (BUGOVI.md 26).
     */
    public void osvjeziUpozorenje() {
        try {
            osvjeziPravilo();
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "NOT pravilo za backup: " + e.getMessage(), e);
        }
    }

    /**
     * Poslije vraćanja backupa: baza sadrži obavijesti iz backupa, pa se upozorenje provjeri iz početka
     * i odmah osvježi (BUGOVI.md 26).
     */
    public void poslijeVracanja() {
        notifikacije.zaboravi();
        pravilo.zaboraviObjavljeno();
        osvjeziUpozorenje();
    }

    private void osvjeziPravilo() {
        try {
            pravilo.provjeri();
        } catch (BackupException e) {
            LOG.log(System.Logger.Level.WARNING, "NOT pravilo za backup: " + e.getMessage(), e);
        }
    }

    private void provjeriSigurno() {
        try {
            provjeri();
        } catch (Exception e) {
            // Izuzetak ne smije zaustaviti raspored; greška je već prijavljena notifikacijom.
            LOG.log(System.Logger.Level.WARNING, "Automatski backup: " + e.getMessage(), e);
        }
    }
}
