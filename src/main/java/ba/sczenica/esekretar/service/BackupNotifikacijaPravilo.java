package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.model.BackupFajl;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

/**
 * NOT pravilo (FR-18): upozorenje kad je posljednji backup stariji od N dana
 * (N iz Postavki, npr. 7), ili kad backup još nije napravljen.
 */
public class BackupNotifikacijaPravilo {

    /** Isto kao {@code notifikacija.tip} iz V1__init.sql. */
    public static final String KLJUC = "BACKUP_ZASTARIO";

    private final BackupService backupService;
    private final BackupPostavke postavke;
    private final NotifikacijaObjava notifikacije;
    private final Clock sat;

    public BackupNotifikacijaPravilo(BackupService backupService, BackupPostavke postavke,
                                     NotifikacijaObjava notifikacije, Clock sat) {
        this.backupService = Objects.requireNonNull(backupService);
        this.postavke = Objects.requireNonNull(postavke);
        this.notifikacije = Objects.requireNonNull(notifikacije);
        this.sat = Objects.requireNonNull(sat);
    }

    /** Objavljuje ili uklanja notifikaciju. Vraća {@code true} ako je upozorenje aktivno. */
    public boolean provjeri() throws BackupException {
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
