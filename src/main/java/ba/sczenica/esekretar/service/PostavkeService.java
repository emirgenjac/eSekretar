package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.KorisnikDao;
import ba.sczenica.esekretar.dao.PostavkeDao;
import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import ba.sczenica.esekretar.model.Tema;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Postavke ustanove, backupa i teme (FR-20). Implementira {@link BackupPostavke},
 * pa backup čita vrijednosti iz baze pri svakom pozivu.
 */
public class PostavkeService implements BackupPostavke {

    public static final String USTANOVA_NAZIV = "ustanova.naziv";
    public static final String USTANOVA_ADRESA = "ustanova.adresa";
    public static final String MYSQLDUMP = "backup.mysqldump_putanja";
    public static final String FOLDER = "backup.folder";
    public static final String INTERVAL = "backup.interval_dana";
    public static final String UPOZORENJE = "notifikacija.backup_dana";

    static final int MIN_DANA = 1;
    static final int MAX_DANA = 365;
    private static final int MAX_TEKST = 1000;

    private final PostavkeDao postavkeDao;
    private final KorisnikDao korisnikDao;
    private final Session session;
    private final Audit audit;

    public PostavkeService(PostavkeDao postavkeDao, KorisnikDao korisnikDao, Session session) {
        this(postavkeDao, korisnikDao, session, Audit.NISTA);
    }

    public PostavkeService(PostavkeDao postavkeDao, KorisnikDao korisnikDao, Session session, Audit audit) {
        this.postavkeDao = Objects.requireNonNull(postavkeDao, "postavkeDao");
        this.korisnikDao = Objects.requireNonNull(korisnikDao, "korisnikDao");
        this.session = Objects.requireNonNull(session, "session");
        this.audit = Objects.requireNonNull(audit, "audit");
    }

    public String nazivUstanove() {
        String naziv = tekst(USTANOVA_NAZIV);
        return naziv == null || naziv.isBlank() ? "JU Studentski centar Zenica" : naziv;
    }

    public PostavkeEkran ucitaj() {
        return new PostavkeEkran(tekst(USTANOVA_NAZIV), tekst(USTANOVA_ADRESA), tekst(MYSQLDUMP), tekst(FOLDER),
                brojIliNula(INTERVAL), brojIliNula(UPOZORENJE));
    }

    public void sacuvaj(String naziv, String adresa, String mysqldump, String folder, String interval, String upozorenje) {
        String cistiNaziv = naziv == null ? "" : naziv.trim();
        String cistaAdresa = praznoKaoNull(adresa);
        String cistiDump = praznoKaoNull(mysqldump);
        String cistiFolder = praznoKaoNull(folder);
        Map<String, String> greske = new LinkedHashMap<>();
        if (cistiNaziv.isBlank()) {
            greske.put("naziv", "Naziv ustanove je obavezno polje.");
        } else if (cistiNaziv.length() > MAX_TEKST) {
            greske.put("naziv", "Naziv ustanove je predugačak.");
        }
        if (cistaAdresa != null && cistaAdresa.length() > MAX_TEKST) {
            greske.put("adresa", "Adresa je predugačka.");
        }
        if (cistiDump != null && cistiDump.length() > MAX_TEKST) {
            greske.put("mysqldump", "Putanja do mysqldump je predugačka.");
        }
        if (cistiFolder != null && cistiFolder.length() > MAX_TEKST) {
            greske.put("folder", "Folder backupa je predugačak.");
        }
        Integer dani = dani(interval, "interval", "Interval backupa", greske);
        Integer upozorenjeDana = dani(upozorenje, "upozorenje", "Upozorenje za backup", greske);
        if (!greske.isEmpty()) {
            throw new ValidacijaException(greske);
        }
        PostavkeEkran stare = ucitaj();
        upisi(USTANOVA_NAZIV, cistiNaziv);
        upisi(USTANOVA_ADRESA, cistaAdresa);
        upisi(MYSQLDUMP, cistiDump);
        upisi(FOLDER, cistiFolder);
        upisi(INTERVAL, Integer.toString(dani));
        upisi(UPOZORENJE, Integer.toString(upozorenjeDana));
        Izmjene izmjene = new Izmjene()
                .polje("naziv ustanove", stare.naziv(), cistiNaziv)
                .polje("adresa", stare.adresa(), cistaAdresa)
                .polje("mysqldump", stare.mysqldump(), cistiDump)
                .polje("folder backupa", stare.folder(), cistiFolder)
                .polje("interval backupa (dana)", stare.intervalDana(), dani)
                .polje("upozorenje za backup (dana)", stare.upozorenjeDana(), upozorenjeDana);
        if (!izmjene.prazno()) {
            audit.zabiljezi(AkcijaAudita.IZMJENA, PodrucjeAudita.POSTAVKE, null, izmjene.opis("Izmijenjene postavke"));
        }
    }

    /** Tema prijavljenog korisnika. Bez sesije ostaje svijetla. */
    public Tema trenutnaTema() {
        if (session.otvorena() && session.korisnik().getTema() != null) {
            return session.korisnik().getTema();
        }
        return Tema.SVIJETLA;
    }

    /**
     * Pamti temu na prijavljenom nalogu.
     *
     * @return {@code true} ako je upisana u bazu
     */
    public boolean promijeniTemu(Tema tema) {
        Objects.requireNonNull(tema, "tema");
        if (!session.otvorena()) {
            return false;
        }
        korisnikDao.updateTema(session.korisnikId(), tema);
        session.korisnik().setTema(tema);
        return true;
    }

    @Override
    public Path mysqldumpPutanja() {
        return Path.of(obavezno(MYSQLDUMP, "Putanja do mysqldump nije postavljena u Postavkama."));
    }

    @Override
    public Path backupFolder() {
        return Path.of(obavezno(FOLDER, "Folder backupa nije postavljen u Postavkama."));
    }

    @Override
    public int intervalDana() {
        return obavezanBroj(INTERVAL, "Interval backupa u Postavkama nije ispravan.");
    }

    @Override
    public int upozorenjeNakonDana() {
        return obavezanBroj(UPOZORENJE, "Broj dana za upozorenje o backupu nije ispravan.");
    }

    private String tekst(String kljuc) {
        return postavkeDao.vrijednost(kljuc);
    }

    private void upisi(String kljuc, String vrijednost) {
        if (postavkeDao.sacuvaj(kljuc, vrijednost) == 0) {
            throw new PoslovnoPraviloException("Nepoznata postavka: " + kljuc);
        }
    }

    private String obavezno(String kljuc, String poruka) {
        String vrijednost = tekst(kljuc);
        if (vrijednost == null || vrijednost.isBlank()) {
            throw new IllegalStateException(poruka);
        }
        return vrijednost.trim();
    }

    private int obavezanBroj(String kljuc, String poruka) {
        String vrijednost = tekst(kljuc);
        try {
            int broj = Integer.parseInt(vrijednost == null ? "" : vrijednost.trim());
            if (broj < MIN_DANA || broj > MAX_DANA) {
                throw new NumberFormatException();
            }
            return broj;
        } catch (NumberFormatException ex) {
            throw new IllegalStateException(poruka);
        }
    }

    private int brojIliNula(String kljuc) {
        try {
            return obavezanBroj(kljuc, "");
        } catch (IllegalStateException ex) {
            return 0;
        }
    }

    private static Integer dani(String unos, String polje, String naziv, Map<String, String> greske) {
        String tekst = unos == null ? "" : unos.trim();
        try {
            int broj = Integer.parseInt(tekst);
            if (broj < MIN_DANA || broj > MAX_DANA) {
                greske.put(polje, naziv + " mora biti između " + MIN_DANA + " i " + MAX_DANA + " dana.");
                return null;
            }
            return broj;
        } catch (NumberFormatException ex) {
            greske.put(polje, naziv + " mora biti cijeli broj dana.");
            return null;
        }
    }

    private static String praznoKaoNull(String vrijednost) {
        if (vrijednost == null) {
            return null;
        }
        String cisto = vrijednost.trim();
        return cisto.isEmpty() ? null : cisto;
    }

    /** Polja ekrana Postavke. Prazna putanja je {@code null}. */
    public record PostavkeEkran(String naziv, String adresa, String mysqldump, String folder,
                                int intervalDana, int upozorenjeDana) {
    }
}
