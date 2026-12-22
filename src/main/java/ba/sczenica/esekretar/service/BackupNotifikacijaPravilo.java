package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.model.BackupFajl;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

/**
 * NOT pravilo (FR-18): upozorenje kad je posljednji backup stariji od N dana
 * (N iz Postavki, npr. 7), kad backup još nije napravljen, ili kad backup nije podešen
 * u Postavkama (nema foldera ili putanje do mysqldump).
 */
public class BackupNotifikacijaPravilo {

    /** Isto kao {@code notifikacija.tip} iz V1__init.sql. */
    public static final String KLJUC = "BACKUP_ZASTARIO";

    private final BackupService backupService;
    private final BackupPostavke postavke;
    private final ObjavaBezPonavljanja notifikacije;
    private final Clock sat;

    public BackupNotifikacijaPravilo(BackupService backupService, BackupPostavke postavke,
                                     NotifikacijaObjava notifikacije, Clock sat) {
        this.backupService = Objects.requireNonNull(backupService);
        this.postavke = Objects.requireNonNull(postavke);
        // Provjera ide svakih sat vremena; ista poruka se ne objavljuje ponovo (BUGOVI.md 26).
        this.notifikacije = new ObjavaBezPonavljanja(notifikacije);
        this.sat = Objects.requireNonNull(sat);
    }

    /** Poslije vraćanja backupa: obavijesti u bazi više nisu one koje je pravilo objavilo. */
    public synchronized void zaboraviObjavljeno() {
        notifikacije.zaboravi();
    }

    /** Objavljuje ili uklanja notifikaciju. Vraća {@code true} ako je upozorenje aktivno. */
    public synchronized boolean provjeri() throws BackupException {
        Optional<String> nepodeseno = postavke.nepodeseno();
        if (nepodeseno.isPresent()) {
            notifikacije.objavi(KLJUC, "Backup", "Backup nije podešen: " + nepodeseno.get()
                    + " Automatski backup ne radi dok se to ne postavi.");
            return true;
        }
        int dana = postavke.upozorenjeNakonDana();
        Optional<BackupFajl> posljednji = backupService.posljednjiBackup();
        LocalDateTime sada = LocalDateTime.now(sat);
        if (posljednji.isEmpty()) {
            notifikacije.objavi(KLJUC, "Backup", "Još nije napravljen nijedan backup baze.");
            return true;
        }
        long starost = Duration.between(posljednji.get().kreiran(), sada).toDays();
        if (starost >= dana) {
            notifikacije.objavi(KLJUC, "Backup",
                    "Posljednji backup je star " + starost + " dana (" + posljednji.get().imeFajla() + ").");
            return true;
        }
        notifikacije.ukloni(KLJUC);
        return false;
    }
}
