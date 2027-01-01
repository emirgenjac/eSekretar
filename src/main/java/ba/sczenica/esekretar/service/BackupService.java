package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.BackupZapisDao;
import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.BackupFajl;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import ba.sczenica.esekretar.model.TipBackupZapisa;
import ba.sczenica.esekretar.model.VrstaBackupa;
import ba.sczenica.esekretar.util.MysqlOpcijeFajl;
import ba.sczenica.esekretar.util.ProcessRunner;
import ba.sczenica.esekretar.util.ProgramNijePokrenutException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Backup i restore baze preko mysqldump/mysql (FR-19, NFR-08).
 *
 * <p>Dump uključuje sve tabele, i fotografije (BLOB kao hex). Lozinka se šalje alatima
 * preko privremenog option fajla, nikad kroz komandnu liniju. Backup se prvo piše u
 * {@code .part} fajl i tek nakon uspjeha dobija konačno ime, pa u listi nikad nema
 * polovičnih backupa.</p>
 *
 * <p>Lista backupa se čita iz foldera (ime fajla nosi vrijeme i vrstu), jer restore vraća i
 * staru historiju u bazi. Svaki pokušaj se dodatno bilježi u {@code backup_zapis}; greška pri
 * tom upisu ne ruši backup.</p>
 *
 * <p>Metode su blokirajuće; pozivati ih iz pozadinskog Task-a (NFR-04).</p>
 */
public class BackupService {

    /** Tekst koji korisnik mora upisati u drugom koraku potvrde restore-a. */
    public static final String RIJEC_POTVRDE = "VRATI";

    private static final System.Logger LOG = System.getLogger(BackupService.class.getName());
    private static final Duration TIMEOUT = Duration.ofMinutes(30);
    private static final String ZAGLAVLJE_DUMPA = "-- MySQL dump";
    private static final String KRAJ_DUMPA = "-- Dump completed";

    private final BackupPostavke postavke;
    private final PodaciKonekcije konekcija;
    private final ProcessRunner procesi;
    private final Clock sat;
    private final BackupZapisDao zapisi;
    private final Supplier<Long> trenutniKorisnik;
    private final ReentrantLock zakljucavanje = new ReentrantLock();
    private final Audit audit;

    /**
     * @param trenutniKorisnik id prijavljenog korisnika iz sesije (E-03), ili {@code null} kad niko nije prijavljen
     */
    public BackupService(BackupPostavke postavke, PodaciKonekcije konekcija, ProcessRunner procesi,
                         BackupZapisDao zapisi, Supplier<Long> trenutniKorisnik, Clock sat) {
        this(postavke, konekcija, procesi, zapisi, trenutniKorisnik, sat, Audit.NISTA);
    }

    public BackupService(BackupPostavke postavke, PodaciKonekcije konekcija, ProcessRunner procesi,
                         BackupZapisDao zapisi, Supplier<Long> trenutniKorisnik, Clock sat, Audit audit) {
        this.audit = Objects.requireNonNull(audit, "audit");
        this.postavke = Objects.requireNonNull(postavke, "postavke");
        this.konekcija = Objects.requireNonNull(konekcija, "konekcija");
        this.procesi = Objects.requireNonNull(procesi, "procesi");
        this.zapisi = Objects.requireNonNull(zapisi, "zapisi");
        this.trenutniKorisnik = Objects.requireNonNull(trenutniKorisnik, "trenutniKorisnik");
        this.sat = Objects.requireNonNull(sat, "sat");
    }

    /** Pravi novi backup trenutnog stanja baze. */
    public BackupFajl napraviBackup(VrstaBackupa vrsta) throws BackupException {
        Objects.requireNonNull(vrsta, "vrsta");
        zakljucaj();
        try {
            BackupFajl b = napraviBackupBezZakljucavanja(vrsta);
            zabiljezi(TipBackupZapisa.za(vrsta), b.putanja(), b.velicina(), true, vrsta.opis(), vrsta);
            if (vrsta != VrstaBackupa.AUTOMATSKI) {
                // Automatski backup se ne bilježi u historiju promjena; vidi se u listi backupa.
                audit.zabiljezi(AkcijaAudita.BACKUP, PodrucjeAudita.BACKUP, null,
                        "Napravljen backup " + b.imeFajla() + " (" + vrsta.opis() + ")");
            }
            return b;
        } catch (BackupException e) {
            zabiljezi(TipBackupZapisa.za(vrsta), postavke.backupFolder(), null, false, e.getMessage(), vrsta);
            throw e;
        } finally {
            zakljucavanje.unlock();
        }
    }

    /**
     * Vraća bazu na stanje iz backupa. Prije toga pravi sigurnosni backup trenutnog stanja.
     * Ako vraćanje ne uspije, pokušava vratiti sigurnosni backup.
     *
     * @param potvrda tekst koji je korisnik upisao; mora biti {@value #RIJEC_POTVRDE}
     * @return sigurnosni backup napravljen prije vraćanja
     */
    public BackupFajl vratiBackup(BackupFajl backup, String potvrda) throws BackupException {
        Objects.requireNonNull(backup, "backup");
        if (potvrda == null || !RIJEC_POTVRDE.equals(potvrda.strip())) {
            throw new BackupException("Za vraćanje baze upišite " + RIJEC_POTVRDE + ".");
        }
        provjeriDump(backup.putanja());
        zakljucaj();
        try {
            BackupFajl sigurnosni = napraviBackupBezZakljucavanja(VrstaBackupa.PRIJE_VRACANJA);
            try {
                pokreniMysql(backup.putanja());
            } catch (BackupException greska) {
                LOG.log(System.Logger.Level.ERROR, "Vraćanje nije uspjelo, vraćam sigurnosni backup", greska);
                try {
                    pokreniMysql(sigurnosni.putanja());
                } catch (BackupException drugaGreska) {
                    greska.addSuppressed(drugaGreska);
                    throw new BackupException("Vraćanje nije uspjelo, a ni povratak na stanje prije vraćanja. "
                            + "Baza može biti nepotpuna. Ručno vratite " + sigurnosni.imeFajla() + ". "
                            + "Greška: " + greska.getMessage(), greska);
                }
                zabiljezi(TipBackupZapisa.RESTORE, backup.putanja(), backup.velicina(), false,
                        greska.getMessage(), null);
                throw new BackupException("Vraćanje nije uspjelo. Baza je vraćena na stanje prije pokušaja. "
                        + "Greška: " + greska.getMessage(), greska);
            }
            // Upis ide poslije vraćanja, inače bi ga restore obrisao.
            zabiljezi(TipBackupZapisa.RESTORE, backup.putanja(), backup.velicina(), true,
                    "Sigurnosni backup prije vraćanja: " + sigurnosni.imeFajla(), null);
            // Historija promjena je sada ona iz backupa; ovaj red kaže odakle je vraćena.
            audit.zabiljezi(AkcijaAudita.RESTORE, PodrucjeAudita.BACKUP, null,
                    "Baza vraćena iz " + backup.imeFajla() + "; sigurnosni backup prije vraćanja: "
                            + sigurnosni.imeFajla());
            LOG.log(System.Logger.Level.INFO, "Baza vraćena iz {0}", backup.imeFajla());
            return sigurnosni;
        } finally {
            zakljucavanje.unlock();
        }
    }

    /** Svi backupi u folderu, najnoviji prvi. */
    public List<BackupFajl> listaBackupa() throws BackupException {
        Path folder = postavke.backupFolder();
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        List<BackupFajl> lista = new ArrayList<>();
        try (Stream<Path> fajlovi = Files.list(folder)) {
            for (Path p : (Iterable<Path>) fajlovi::iterator) {
                if (Files.isRegularFile(p)) {
                    BackupFajl.izImena(p, Files.size(p)).ifPresent(lista::add);
                }
            }
        } catch (IOException e) {
            throw new BackupException("Ne mogu pročitati folder backupa: " + folder, e);
        }
        lista.sort(Comparator.comparing(BackupFajl::kreiran)
                .thenComparing(BackupFajl::imeFajla).reversed());
        return lista;
    }

    /**
     * Najnoviji backup koji nije iz budućnosti. Fajl s kasnijim datumom u imenu (npr. kopiran
     * s računara s pogrešnim satom) ostaje u listi, ali se ne računa kao posljednji backup,
     * inače bi automatski backup i upozorenje stali do tog datuma.
     */
    public Optional<BackupFajl> posljednjiBackup() throws BackupException {
        LocalDateTime sada = LocalDateTime.now(sat);
        return listaBackupa().stream()
                .filter(b -> !b.kreiran().isAfter(sada))
                .findFirst();
    }

    /** Kada je na redu sljedeći automatski backup (za prikaz na ekranu). */
    public Optional<LocalDateTime> sljedeciAutomatski() throws BackupException {
        return posljednjiBackup().map(b -> b.kreiran().plusDays(postavke.intervalDana()));
    }

    public int intervalDana() {
        return postavke.intervalDana();
    }

    public Path folderBackupa() {
        return postavke.backupFolder();
    }

    /** Putanja do mysql klijenta: isti folder kao mysqldump. */
    Path mysqlPutanja() {
        Path dump = postavke.mysqldumpPutanja();
        String ime = dump.getFileName().toString();
        String mysql = ime.toLowerCase().endsWith(".exe") ? "mysql.exe" : "mysql";
        Path folder = dump.getParent();
        return folder == null ? Path.of(mysql) : folder.resolve(mysql);
    }

    private BackupFajl napraviBackupBezZakljucavanja(VrstaBackupa vrsta) throws BackupException {
        Path folder = postavke.backupFolder();
        LocalDateTime sada = LocalDateTime.now(sat).withSecond(0).withNano(0);
        Path cilj;
        Path privremeni;
        try {
            Files.createDirectories(folder);
            cilj = slobodnoIme(folder, sada, vrsta);
            privremeni = cilj.resolveSibling(cilj.getFileName() + ".part");
        } catch (IOException e) {
            throw new BackupException("Ne mogu pripremiti folder backupa: " + folder, e);
        }

        try (MysqlOpcijeFajl opcije = opcije()) {
            List<String> komanda = List.of(
                    postavke.mysqldumpPutanja().toString(),
                    opcije.argument(),
                    "--single-transaction",
                    "--routines",
                    "--triggers",
                    "--hex-blob",
                    "--no-tablespaces",
                    "--set-gtid-purged=OFF",
                    "--default-character-set=utf8mb4",
                    konekcija.baza());
            ProcessRunner.Rezultat r = procesi.pokreni(komanda, null, privremeni, TIMEOUT);
            if (!r.uspjesno()) {
                throw new BackupException("mysqldump nije uspio (kod " + r.izlazniKod() + "): " + r.greska());
            }
            provjeriDump(privremeni);
            Files.move(privremeni, cilj, StandardCopyOption.ATOMIC_MOVE);
            BackupFajl rezultat = new BackupFajl(cilj, sada, vrsta, Files.size(cilj));
            LOG.log(System.Logger.Level.INFO, "Backup napravljen: {0}", rezultat.imeFajla());
            return rezultat;
        } catch (ProgramNijePokrenutException e) {
            throw nijePokrenut("mysqldump", postavke.mysqldumpPutanja(), e);
        } catch (IOException e) {
            throw new BackupException("Backup nije uspio: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BackupException("Backup je prekinut.", e);
        } finally {
            obrisiTiho(privremeni);
        }
    }

    private void pokreniMysql(Path dump) throws BackupException {
        try (MysqlOpcijeFajl opcije = opcije()) {
            List<String> komanda = List.of(
                    mysqlPutanja().toString(),
                    opcije.argument(),
                    "--default-character-set=utf8mb4",
                    konekcija.baza());
            ProcessRunner.Rezultat r = procesi.pokreni(komanda, dump, null, TIMEOUT);
            if (!r.uspjesno()) {
                throw new BackupException("mysql nije uspio (kod " + r.izlazniKod() + "): " + r.greska());
            }
        } catch (ProgramNijePokrenutException e) {
            throw nijePokrenut("mysql", mysqlPutanja(), e);
        } catch (IOException e) {
            throw new BackupException("Vraćanje nije uspjelo: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BackupException("Vraćanje je prekinuto.", e);
        }
    }

    /** Poruka za pogrešnu putanju; mysql se traži u istom folderu kao mysqldump, pa je postavka ista. */
    private static BackupException nijePokrenut(String program, Path putanja, ProgramNijePokrenutException uzrok) {
        return new BackupException("Program " + program + " se ne može pokrenuti: " + putanja
                + ". Provjerite „Putanja mysqldump“ u Postavkama.", uzrok);
    }

    /**
     * Upis u backup_zapis. Korisnik se ne upisuje za automatski backup, ni nakon restore-a
     * (id korisnika iz sesije možda ne postoji u vraćenoj bazi).
     */
    private void zabiljezi(TipBackupZapisa tip, Path putanja, Long velicina, boolean uspjesno, String poruka,
                           VrstaBackupa vrsta) {
        Long korisnik = vrsta == null || vrsta == VrstaBackupa.AUTOMATSKI ? null : trenutniKorisnik.get();
        try {
            zapisi.zapisi(tip, putanja.toString(), velicina, uspjesno, poruka, korisnik);
        } catch (Exception e) {
            LOG.log(System.Logger.Level.WARNING, "Ne mogu upisati backup_zapis: " + e.getMessage(), e);
        }
    }

    private MysqlOpcijeFajl opcije() throws IOException {
        return MysqlOpcijeFajl.napravi(konekcija.host(), konekcija.port(), konekcija.korisnik(), konekcija.lozinka());
    }

    private void zakljucaj() throws BackupException {
        if (!zakljucavanje.tryLock()) {
            throw new BackupException("Backup ili vraćanje baze je već u toku.");
        }
    }

    private static Path slobodnoIme(Path folder, LocalDateTime vrijeme, VrstaBackupa vrsta) {
        for (int i = 1; ; i++) {
            Path p = folder.resolve(BackupFajl.napraviIme(vrijeme, vrsta, i));
            if (!Files.exists(p)) {
                return p;
            }
        }
    }

    /** Provjerava da je fajl potpun mysqldump (zaglavlje na početku, oznaka kraja na kraju). */
    static void provjeriDump(Path fajl) throws BackupException {
        try {
            if (!Files.isRegularFile(fajl) || Files.size(fajl) == 0) {
                throw new BackupException("Backup fajl ne postoji ili je prazan: " + fajl.getFileName());
            }
            String pocetak;
            try (BufferedReader r = Files.newBufferedReader(fajl, StandardCharsets.UTF_8)) {
                pocetak = r.readLine();
            }
            if (pocetak == null || !pocetak.startsWith(ZAGLAVLJE_DUMPA)) {
                throw new BackupException("Fajl nije mysqldump backup: " + fajl.getFileName());
            }
            if (!kraj(fajl, 512).contains(KRAJ_DUMPA)) {
                throw new BackupException("Backup fajl je nepotpun: " + fajl.getFileName());
            }
        } catch (IOException e) {
            throw new BackupException("Ne mogu pročitati backup fajl: " + fajl.getFileName(), e);
        }
    }

    private static String kraj(Path fajl, int bajtova) throws IOException {
        try (RandomAccessFile raf = new RandomAccessFile(fajl.toFile(), "r")) {
            long duzina = raf.length();
            int n = (int) Math.min(bajtova, duzina);
            byte[] buf = new byte[n];
            raf.seek(duzina - n);
            raf.readFully(buf);
            return new String(buf, StandardCharsets.UTF_8);
        }
    }

    private static void obrisiTiho(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "Ne mogu obrisati " + p, e);
        }
    }
}
