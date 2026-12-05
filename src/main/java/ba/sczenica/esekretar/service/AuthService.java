package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.dao.KorisnikDao;
import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.Korisnik;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import ba.sczenica.esekretar.util.PasswordUtil;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Prijava e-mailom i lozinkom, odjava i blokada nakon 5 uzastopnih promašaja (FR-01).
 * Dok je {@code prijava.ukljucena=false}, aplikacija ovaj servis ne zove pri startu.
 */
public class AuthService {

    static final int MAX_POKUSAJA = 5;
    static final int BLOKADA_MINUTA = 1;
    static final int MIN_DUZINA_LOZINKE = 8;
    static final int MAX_DUZINA_LOZINKE = 72;

    private static final String POGRESNO = "Pogrešan e-mail ili lozinka.";
    private static final DateTimeFormatter VRIJEME = DateTimeFormatter.ofPattern("dd.MM.yyyy. HH:mm");
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final KorisnikDao korisnikDao;
    private final AkademskaGodinaDao godinaDao;
    private final PasswordUtil lozinke;
    private final Session session;
    private final Clock clock;
    private final Audit audit;

    public AuthService(KorisnikDao korisnikDao, AkademskaGodinaDao godinaDao, PasswordUtil lozinke,
                       Session session, Clock clock) {
        this(korisnikDao, godinaDao, lozinke, session, clock, Audit.NISTA);
    }

    public AuthService(KorisnikDao korisnikDao, AkademskaGodinaDao godinaDao, PasswordUtil lozinke,
                       Session session, Clock clock, Audit audit) {
        this.korisnikDao = Objects.requireNonNull(korisnikDao, "korisnikDao");
        this.godinaDao = Objects.requireNonNull(godinaDao, "godinaDao");
        this.lozinke = Objects.requireNonNull(lozinke, "lozinke");
        this.session = Objects.requireNonNull(session, "session");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.audit = Objects.requireNonNull(audit, "audit");
    }

    public AuthService(KorisnikDao korisnikDao, AkademskaGodinaDao godinaDao, PasswordUtil lozinke, Session session) {
        this(korisnikDao, godinaDao, lozinke, session, Clock.systemDefaultZone());
    }

    /**
     * @return nalog; ako {@code moraPromijenitiLozinku}, sesija je otvorena ali glavni prozor čeka novu lozinku
     */
    public Korisnik prijavi(String email, String lozinka) {
        String adresa = email == null ? "" : email.trim();
        Map<String, String> greske = new LinkedHashMap<>();
        if (adresa.isBlank()) {
            greske.put("email", "E-mail je obavezno polje.");
        }
        if (lozinka == null || lozinka.isEmpty()) {
            greske.put("lozinka", "Lozinka je obavezno polje.");
        }
        if (!greske.isEmpty()) {
            throw new ValidacijaException(greske);
        }

        Korisnik korisnik = korisnikDao.findByEmail(adresa).orElse(null);
        if (korisnik == null) {
            audit.zabiljezi(AkcijaAudita.NEUSPJELA_PRIJAVA, PodrucjeAudita.KORISNIK, null,
                    "Neuspjela prijava: nepoznat e-mail " + adresa);
            throw new PoslovnoPraviloException(POGRESNO);
        }
        if (!korisnik.isAktivan()) {
            audit.zabiljezi(AkcijaAudita.NEUSPJELA_PRIJAVA, PodrucjeAudita.KORISNIK, korisnik.getId(),
                    "Neuspjela prijava " + korisnik.getEmail() + ": nalog nije aktivan");
            throw new PoslovnoPraviloException("Nalog nije aktivan.");
        }

        LocalDateTime sad = LocalDateTime.now(clock);
        if (korisnik.getZakljucanDo() != null && korisnik.getZakljucanDo().isAfter(sad)) {
            throw new PoslovnoPraviloException(porukaZakljucan(korisnik.getZakljucanDo()));
        }
        if (korisnik.getZakljucanDo() != null) {
            korisnik.setZakljucanDo(null);
            korisnik.setNeuspjesnePrijave(0);
        }
        if (!lozinke.provjeri(lozinka, korisnik.getLozinkaHash())) {
            odbij(korisnik, sad);
        }

        korisnik.setNeuspjesnePrijave(0);
        korisnik.setZakljucanDo(null);
        korisnik.setPosljednjaPrijava(sad);
        korisnikDao.updatePrijava(korisnik);
        session.otvori(korisnik, godinaDao.findAktivna().orElse(null));
        audit.zabiljezi(AkcijaAudita.PRIJAVA_U_SISTEM, PodrucjeAudita.KORISNIK, korisnik.getId(),
                "Prijava " + korisnik.getEmail());
        return korisnik;
    }

    public void odjavi() {
        Korisnik k = session.korisnik();
        if (k != null) {
            audit.zabiljezi(AkcijaAudita.ODJAVA, PodrucjeAudita.KORISNIK, k.getId(), "Odjava " + k.getEmail());
        }
        session.zatvori();
    }

    /** Nova lozinka za već prijavljen nalog. Skida zastavicu {@code moraPromijenitiLozinku}. */
    public void promijeniLozinku(String nova, String ponovo) {
        Korisnik korisnik = session.korisnik();
        if (korisnik == null) {
            throw new PoslovnoPraviloException("Niste prijavljeni.");
        }
        Map<String, String> greske = new LinkedHashMap<>();
        if (nova == null || nova.length() < MIN_DUZINA_LOZINKE) {
            greske.put("nova", "Nova lozinka mora imati najmanje " + MIN_DUZINA_LOZINKE + " znakova.");
        } else if (nova.length() > MAX_DUZINA_LOZINKE) {
            greske.put("nova", "Nova lozinka smije imati najviše " + MAX_DUZINA_LOZINKE + " znaka.");
        } else if (lozinke.provjeri(nova, korisnik.getLozinkaHash())) {
            greske.put("nova", "Nova lozinka mora biti drugačija od trenutne.");
        }
        if (!Objects.equals(nova, ponovo)) {
            greske.put("ponovo", "Lozinke se ne podudaraju.");
        }
        if (!greske.isEmpty()) {
            throw new ValidacijaException(greske);
        }
        korisnik.setLozinkaHash(lozinke.hash(nova));
        korisnik.setMoraPromijenitiLozinku(false);
        korisnik.setPrivremenaLozinkaDo(null);
        korisnikDao.updatePrijava(korisnik);
        audit.zabiljezi(AkcijaAudita.PROMJENA_LOZINKE, PodrucjeAudita.KORISNIK, korisnik.getId(),
                "Promijenjena lozinka " + korisnik.getEmail());
    }

    private void odbij(Korisnik korisnik, LocalDateTime sad) {
        int pokusaji = korisnik.getNeuspjesnePrijave() + 1;
        audit.zabiljezi(AkcijaAudita.NEUSPJELA_PRIJAVA, PodrucjeAudita.KORISNIK, korisnik.getId(),
                "Neuspjela prijava " + korisnik.getEmail() + ": pogrešna lozinka (" + pokusaji + ". pokušaj)"
                        + (pokusaji >= MAX_POKUSAJA ? ", nalog zaključan " + BLOKADA_MINUTA + " min" : ""));
        if (pokusaji >= MAX_POKUSAJA) {
            korisnik.setNeuspjesnePrijave(0);
            korisnik.setZakljucanDo(sad.plusMinutes(BLOKADA_MINUTA));
            korisnikDao.updatePrijava(korisnik);
            log.warn("Nalog {} zaključan do {}", korisnik.getEmail(), korisnik.getZakljucanDo());
            throw new PoslovnoPraviloException(porukaZakljucan(korisnik.getZakljucanDo()));
        }
        korisnik.setNeuspjesnePrijave(pokusaji);
        korisnikDao.updatePrijava(korisnik);
        throw new PoslovnoPraviloException(POGRESNO);
    }

    private static String porukaZakljucan(LocalDateTime doKad) {
        return "Nalog je zaključan do " + doKad.format(VRIJEME) + ". Pokušajte ponovo kasnije.";
    }
}
