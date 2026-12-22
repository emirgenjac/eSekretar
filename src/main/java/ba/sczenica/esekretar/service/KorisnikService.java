package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.KorisnikDao;
import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.Korisnik;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import ba.sczenica.esekretar.util.PasswordUtil;
import ba.sczenica.esekretar.util.TransactionManager;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Nalozi (FR-03): e-mail, prikazno ime, lozinka, aktivan. Svi nalozi imaju puni pristup.
 * Promjena vlastite lozinke traži trenutnu. Dok je prijava isključena, e-mail se unosi u dijalog.
 */
public class KorisnikService {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int MAX_EMAIL = 150;
    private static final int MAX_IME = 150;

    private final KorisnikDao korisnikDao;
    private final PasswordUtil lozinke;
    private final Session session;
    private final Audit audit;
    /** {@code null} samo u testovima bez baze; tada se snima bez transakcije. */
    private final TransactionManager tx;

    public KorisnikService(KorisnikDao korisnikDao, PasswordUtil lozinke, Session session) {
        this(korisnikDao, lozinke, session, Audit.NISTA, null);
    }

    public KorisnikService(KorisnikDao korisnikDao, PasswordUtil lozinke, Session session, Audit audit) {
        this(korisnikDao, lozinke, session, audit, null);
    }

    public KorisnikService(KorisnikDao korisnikDao, PasswordUtil lozinke, Session session, Audit audit,
                           TransactionManager tx) {
        this.korisnikDao = Objects.requireNonNull(korisnikDao, "korisnikDao");
        this.lozinke = Objects.requireNonNull(lozinke, "lozinke");
        this.session = Objects.requireNonNull(session, "session");
        this.audit = Objects.requireNonNull(audit, "audit");
        this.tx = tx;
    }

    public List<Korisnik> lista() {
        return korisnikDao.findAll();
    }

    /**
     * Novi nalog ({@code id == null}) ili izmjena. Prazna lozinka na izmjeni znači da hash ostaje.
     * Nova ili resetovana lozinka traži promjenu pri sljedećoj prijavi.
     */
    public Korisnik sacuvaj(Long id, String email, String prikaznoIme, String lozinka, String ponovo, boolean aktivan) {
        String adresa = email == null ? "" : email.trim();
        String ime = prikaznoIme == null ? "" : prikaznoIme.trim();
        String nova = lozinka == null ? "" : lozinka;
        String ponovljena = ponovo == null ? "" : ponovo;

        Korisnik postojeci = null;
        if (id != null) {
            postojeci = korisnikDao.findById(id)
                    .orElseThrow(() -> new PoslovnoPraviloException("Nalog ne postoji."));
        }

        Map<String, String> greske = new LinkedHashMap<>();
        if (adresa.isBlank()) {
            greske.put("email", "E-mail je obavezno polje.");
        } else if (adresa.length() > MAX_EMAIL || !EMAIL.matcher(adresa).matches()) {
            greske.put("email", "E-mail nije ispravan.");
        }
        if (ime.isBlank()) {
            greske.put("ime", "Prikazno ime je obavezno polje.");
        } else if (ime.length() > MAX_IME) {
            greske.put("ime", "Prikazno ime smije imati najviše " + MAX_IME + " znakova.");
        }
        if (postojeci == null && nova.isEmpty()) {
            greske.put("lozinka", "Lozinka je obavezna za novi nalog.");
        }
        provjeriNovuLozinku(greske, nova, ponovljena, postojeci == null ? null : postojeci.getLozinkaHash());
        if (!greske.isEmpty()) {
            throw new ValidacijaException(greske);
        }

        if (!aktivan && id != null && id.equals(session.korisnikId())) {
            throw new PoslovnoPraviloException("Ne možeš deaktivirati nalog kojim si prijavljen.");
        }
        Korisnik zaSnimanje = postojeci;
        return uTransakciji(() -> snimi(zaSnimanje, adresa, ime, nova, aktivan));
    }

    /**
     * Provjera "bar jedan aktivan nalog" i upis u istoj transakciji. Kod deaktivacije se prvo zaključaju
     * svi nalozi, pa druga istovremena deaktivacija čeka i vidi ovu (BUGOVI.md 24).
     */
    private Korisnik snimi(Korisnik postojeci, String adresa, String ime, String nova, boolean aktivan) {
        Long id = postojeci == null ? null : postojeci.getId();
        if (!aktivan && (postojeci == null || postojeci.isAktivan())) {
            korisnikDao.zakljucajSve();
            if (nemaDrugogAktivnog(id)) {
                throw new PoslovnoPraviloException("Mora ostati bar jedan aktivan nalog.");
            }
        }

        Optional<Korisnik> istiEmail = korisnikDao.findByEmail(adresa);
        if (istiEmail.isPresent() && (postojeci == null || !istiEmail.get().getId().equals(postojeci.getId()))) {
            throw new PoslovnoPraviloException("E-mail je već zauzet.");
        }

        if (postojeci == null) {
            Korisnik novi = new Korisnik();
            novi.setEmail(adresa);
            novi.setPrikaznoIme(ime);
            novi.setAktivan(aktivan);
            novi.setLozinkaHash(lozinke.hash(nova));
            novi.setMoraPromijenitiLozinku(true);
            Long noviId = korisnikDao.insert(novi);
            audit.zabiljezi(AkcijaAudita.DODAVANJE, PodrucjeAudita.KORISNIK, noviId,
                    "Dodan korisnik " + adresa + " (" + ime + ")" + (aktivan ? "" : ", neaktivan"));
            return novi;
        }

        Izmjene izmjene = new Izmjene()
                .polje("e-mail", postojeci.getEmail(), adresa)
                .polje("prikazno ime", postojeci.getPrikaznoIme(), ime)
                .polje("aktivan", postojeci.isAktivan(), aktivan);
        postojeci.setEmail(adresa);
        postojeci.setPrikaznoIme(ime);
        postojeci.setAktivan(aktivan);
        if (!nova.isEmpty()) {
            postojeci.setLozinkaHash(lozinke.hash(nova));
            postojeci.setMoraPromijenitiLozinku(true);
            postojeci.setPrivremenaLozinkaDo(null);
            postojeci.setNeuspjesnePrijave(0);
            postojeci.setZakljucanDo(null);
        }
        korisnikDao.updateNalog(postojeci);
        uskladiSesiju(postojeci);
        if (!nova.isEmpty()) {
            izmjene.dodaj("postavljena nova lozinka");
        }
        audit.zabiljezi(AkcijaAudita.IZMJENA, PodrucjeAudita.KORISNIK, postojeci.getId(),
                izmjene.opis("Izmijenjen korisnik " + adresa));
        return postojeci;
    }

    /**
     * Mijenja lozinku naloga čiju trenutnu lozinku korisnik zna.
     * Ako je sesija otvorena, mijenja se prijavljeni nalog. Inače se nalog traži po e-mailu.
     */
    public void promijeniVlastituLozinku(String email, String trenutna, String nova, String ponovo) {
        Korisnik cilj = nalogZaVlastituLozinku(email, trenutna);
        String novaLozinka = nova == null ? "" : nova;
        Map<String, String> greske = new LinkedHashMap<>();
        if (trenutna == null || trenutna.isEmpty()) {
            greske.put("trenutna", "Trenutna lozinka je obavezno polje.");
        }
        if (novaLozinka.isEmpty()) {
            greske.put("lozinka", "Nova lozinka je obavezno polje.");
        }
        provjeriNovuLozinku(greske, novaLozinka, ponovo == null ? "" : ponovo, cilj.getLozinkaHash());
        if (!greske.isEmpty()) {
            throw new ValidacijaException(greske);
        }
        if (!lozinke.provjeri(trenutna, cilj.getLozinkaHash())) {
            throw new PoslovnoPraviloException("Pogrešan e-mail ili trenutna lozinka.");
        }
        cilj.setLozinkaHash(lozinke.hash(novaLozinka));
        cilj.setMoraPromijenitiLozinku(false);
        cilj.setPrivremenaLozinkaDo(null);
        cilj.setNeuspjesnePrijave(0);
        cilj.setZakljucanDo(null);
        korisnikDao.updateNalog(cilj);
        uskladiSesiju(cilj);
        audit.zabiljezi(AkcijaAudita.PROMJENA_LOZINKE, PodrucjeAudita.KORISNIK, cilj.getId(),
                "Promijenjena lozinka " + cilj.getEmail());
    }

    private Korisnik nalogZaVlastituLozinku(String email, String trenutna) {
        if (session.otvorena()) {
            return korisnikDao.findById(session.korisnikId())
                    .orElseThrow(() -> new PoslovnoPraviloException("Nalog ne postoji."));
        }
        String adresa = email == null ? "" : email.trim();
        if (adresa.isBlank() || trenutna == null || trenutna.isEmpty()) {
            Map<String, String> greske = new LinkedHashMap<>();
            if (adresa.isBlank()) {
                greske.put("email", "E-mail je obavezno polje.");
            }
            if (trenutna == null || trenutna.isEmpty()) {
                greske.put("trenutna", "Trenutna lozinka je obavezno polje.");
            }
            throw new ValidacijaException(greske);
        }
        return korisnikDao.findByEmail(adresa).orElseThrow(
                () -> new PoslovnoPraviloException("Pogrešan e-mail ili trenutna lozinka."));
    }

    private void provjeriNovuLozinku(Map<String, String> greske, String nova, String ponovljena, String postojeciHash) {
        if (nova.isEmpty()) {
            if (!ponovljena.isEmpty()) {
                greske.put("ponovo", "Lozinke se ne podudaraju.");
            }
            return;
        }
        if (nova.length() < AuthService.MIN_DUZINA_LOZINKE) {
            greske.put("lozinka", "Lozinka mora imati najmanje " + AuthService.MIN_DUZINA_LOZINKE + " znakova.");
        } else if (nova.length() > AuthService.MAX_DUZINA_LOZINKE) {
            greske.put("lozinka", "Lozinka smije imati najviše " + AuthService.MAX_DUZINA_LOZINKE + " znaka.");
        } else if (postojeciHash != null && lozinke.provjeri(nova, postojeciHash)) {
            greske.put("lozinka", "Nova lozinka mora biti drugačija od trenutne.");
        }
        if (!nova.equals(ponovljena)) {
            greske.put("ponovo", "Lozinke se ne podudaraju.");
        }
    }

    private <R> R uTransakciji(Supplier<R> posao) {
        return tx == null ? posao.get() : tx.inTransaction(posao);
    }

    private boolean nemaDrugogAktivnog(Long id) {
        return korisnikDao.findAll().stream()
                .noneMatch(k -> k.isAktivan() && (id == null || !k.getId().equals(id)));
    }

    private void uskladiSesiju(Korisnik sacuvan) {
        Korisnik uSesiji = session.korisnik();
        if (uSesiji == null || !uSesiji.getId().equals(sacuvan.getId())) {
            return;
        }
        uSesiji.setEmail(sacuvan.getEmail());
        uSesiji.setPrikaznoIme(sacuvan.getPrikaznoIme());
        uSesiji.setAktivan(sacuvan.isAktivan());
        uSesiji.setLozinkaHash(sacuvan.getLozinkaHash());
        uSesiji.setMoraPromijenitiLozinku(sacuvan.isMoraPromijenitiLozinku());
        uSesiji.setNeuspjesnePrijave(sacuvan.getNeuspjesnePrijave());
        uSesiji.setZakljucanDo(sacuvan.getZakljucanDo());
    }
}
