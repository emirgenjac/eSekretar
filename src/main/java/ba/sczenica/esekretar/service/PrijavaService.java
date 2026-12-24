package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.PrijavaDao;
import ba.sczenica.esekretar.dao.PrijavaStatusHistorijaDao;
import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.PrijavaStatusHistorija;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.util.TransactionManager;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Prijave po AG (FR-06). Jedina klasa koja mijenja status prijave ({@link #promijeniStatus}); svaka promjena,
 * uključujući prvi unos, upisuje red u historiju u istoj transakciji (dijagram stanja D-03).
 */
public class PrijavaService {

    static final String NAPOMENA_UNOS = "Unos prijave";
    private static final BigDecimal MAX_BODOVI = new BigDecimal("9999.99");
    private static final int MAX_RAZLOG = 500;

    private final PrijavaDao prijavaDao;
    private final PrijavaStatusHistorijaDao historijaDao;
    private final TransactionManager tx;
    private final Supplier<Long> trenutniKorisnik;
    private final Audit audit;

    public PrijavaService(PrijavaDao prijavaDao, PrijavaStatusHistorijaDao historijaDao, TransactionManager tx,
                          Supplier<Long> trenutniKorisnik) {
        this(prijavaDao, historijaDao, tx, trenutniKorisnik, Audit.NISTA);
    }

    public PrijavaService(PrijavaDao prijavaDao, PrijavaStatusHistorijaDao historijaDao, TransactionManager tx,
                          Supplier<Long> trenutniKorisnik, Audit audit) {
        this.prijavaDao = Objects.requireNonNull(prijavaDao);
        this.historijaDao = Objects.requireNonNull(historijaDao);
        this.tx = Objects.requireNonNull(tx);
        this.trenutniKorisnik = Objects.requireNonNull(trenutniKorisnik);
        this.audit = Objects.requireNonNull(audit);
    }

    /** Nova prijava je uvijek PRIJAVLJEN; jedna prijava po studentu u AG; ugovor jedinstven u AG. */
    public Long kreiraj(Prijava p) {
        return kreiraj(p, NAPOMENA_UNOS);
    }

    /** Prenos u novu AG (M-04): ista pravila kao unos, u historiji piše odakle je prijava prenesena. */
    Long kreirajPrenosom(Prijava p, String napomenaHistorije) {
        Objects.requireNonNull(p.getPrethodnaPrijavaId(), "prethodnaPrijavaId");
        return kreiraj(p, napomenaHistorije);
    }

    private Long kreiraj(Prijava p, String napomenaHistorije) {
        Objects.requireNonNull(p.getStudentId(), "studentId");
        Objects.requireNonNull(p.getAkademskaGodinaId(), "akademskaGodinaId");
        pripremi(p);
        return tx.inTransaction(() -> {
            if (prijavaDao.findByStudentAndGodina(p.getStudentId(), p.getAkademskaGodinaId()).isPresent()) {
                throw new PoslovnoPraviloException("Student već ima prijavu za ovu akademsku godinu.");
            }
            provjeriUgovor(p);
            p.setStatus(StatusPrijave.PRIJAVLJEN);
            Long id = prijavaDao.insert(p);
            historijaDao.insert(new PrijavaStatusHistorija(id, null, StatusPrijave.PRIJAVLJEN, napomenaHistorije,
                    trenutniKorisnik.get()));
            audit.zabiljezi(AkcijaAudita.DODAVANJE, PodrucjeAudita.PRIJAVA, id,
                    (NAPOMENA_UNOS.equals(napomenaHistorije) ? "Nova prijava: " : napomenaHistorije + ": ")
                            + audit.studentPrijave(id)
                            + (p.getBrojUgovora() == null ? "" : ", ugovor " + p.getBrojUgovora()));
            return id;
        });
    }

    /** Mijenja podatke prijave; status ostaje kakav jeste. */
    public void izmijeni(Prijava p) {
        Objects.requireNonNull(p.getId(), "id");
        pripremi(p);
        tx.inTransaction(() -> {
            Prijava postojeca = getPrijava(p.getId());
            p.setAkademskaGodinaId(postojeca.getAkademskaGodinaId());
            provjeriUgovor(p);
            prijavaDao.update(p);
            audit.zabiljezi(AkcijaAudita.IZMJENA, PodrucjeAudita.PRIJAVA, p.getId(),
                    izmjene(postojeca, p).opis("Izmijenjena prijava: " + audit.studentPrijave(p.getId())));
        });
    }

    /**
     * Prelaz po dijagramu stanja; nedozvoljen prelaz baca {@link NedozvoljenPrelazStatusaException}.
     * Status i red historije se upisuju zajedno ili nikako.
     */
    public void promijeniStatus(Long prijavaId, StatusPrijave novi, String napomena) {
        Objects.requireNonNull(novi, "novi status");
        tx.inTransaction(() -> {
            Prijava p = getPrijava(prijavaId);
            StatusPrijave stari = p.getStatus();
            if (!stari.mozePreciU(novi)) {
                throw new NedozvoljenPrelazStatusaException(stari, novi);
            }
            prijavaDao.updateStatus(prijavaId, novi);
            String nap = StudentService.prazanUNull(napomena);
            historijaDao.insert(new PrijavaStatusHistorija(prijavaId, stari, novi, nap, trenutniKorisnik.get()));
            audit.zabiljezi(AkcijaAudita.PROMJENA_STATUSA, PodrucjeAudita.PRIJAVA, prijavaId,
                    audit.studentPrijave(prijavaId) + ": " + stari + " → " + novi + (nap == null ? "" : " (" + nap + ")"));
        });
    }

    /** PRIJAVLJEN -> LISTA_CEKANJA (D05-03, "Stavi na listu čekanja"). Bodovi idu u napomenu historije. */
    public void staviNaListuCekanja(Long prijavaId) {
        tx.inTransaction(() -> {
            Prijava p = getPrijava(prijavaId);
            promijeniStatus(prijavaId, StatusPrijave.LISTA_CEKANJA,
                    p.getBodovi() == null ? "bez bodova" : "bodovi " + bodovi(p.getBodovi()));
        });
    }

    /**
     * Odbijanje prijave (D05-06): razlog je obavezan, snima se na prijavu i u historiju statusa.
     * Odbiti se može prijavljen ili student na listi čekanja; odbijen se više ne može primiti u ovoj AG.
     */
    public void odbij(Long prijavaId, String razlog) {
        String r = StudentService.prazanUNull(razlog);
        if (r == null) {
            throw new ValidacijaException(Map.of("razlog", "Razlog odbijanja je obavezan."));
        }
        if (r.length() > MAX_RAZLOG) {
            throw new ValidacijaException(Map.of("razlog",
                    "Razlog odbijanja smije imati najviše " + MAX_RAZLOG + " znakova."));
        }
        tx.inTransaction(() -> {
            promijeniStatus(prijavaId, StatusPrijave.ODBIJEN, r);
            prijavaDao.updateRazlogOdbijanja(prijavaId, r);
        });
    }

    /**
     * LISTA_CEKANJA -> PRIMLJEN uz oznaku primljen_naknadno. Zove ga samo ListaCekanjaService, u istoj
     * transakciji sa zaduženjem sobe, da student ne ostane primljen bez sobe.
     */
    void primiSaListe(Long prijavaId, String napomena) {
        tx.inTransaction(() -> {
            Prijava p = getPrijava(prijavaId);
            if (p.getStatus() != StatusPrijave.LISTA_CEKANJA) {
                throw new PoslovnoPraviloException("Student nije na listi čekanja (status: "
                        + p.getStatus().getOpis() + ").");
            }
            prijavaDao.oznaciPrimljenNaknadno(prijavaId);
            promijeniStatus(prijavaId, StatusPrijave.PRIMLJEN, napomena);
        });
    }

    /** Izmjena bodova sa liste čekanja; rang se preračuna pri sljedećem učitavanju liste. */
    public void izmijeniBodove(Long prijavaId, BigDecimal bodovi) {
        if (bodovi != null && (bodovi.signum() < 0 || bodovi.compareTo(MAX_BODOVI) > 0)) {
            throw new ValidacijaException(Map.of("bodovi", "Bodovi moraju biti između 0 i 9999,99."));
        }
        tx.inTransaction(() -> {
            Prijava p = getPrijava(prijavaId);
            BigDecimal novi = bodovi == null ? null : bodovi.setScale(2, RoundingMode.HALF_UP);
            prijavaDao.updateBodovi(prijavaId, novi);
            audit.zabiljezi(AkcijaAudita.IZMJENA, PodrucjeAudita.PRIJAVA, prijavaId,
                    new Izmjene().polje("bodovi", p.getBodovi(), novi)
                            .opis("Izmijenjeni bodovi: " + audit.studentPrijave(prijavaId)));
        });
    }

    static Izmjene izmjene(Prijava stara, Prijava nova) {
        return new Izmjene()
                .polje("fakultet", stara.getFakultet(), nova.getFakultet())
                .polje("godina/ciklus", stara.getGodinaStudijaCiklus(), nova.getGodinaStudijaCiklus())
                .polje("trajanje studija", stara.getTrajanjeStudija(), nova.getTrajanjeStudija())
                .polje("godina upisa", stara.getGodinaUpisa(), nova.getGodinaUpisa())
                .polje("datum prijave", stara.getDatumPrijave(), nova.getDatumPrijave())
                .polje("ugovor", stara.getBrojUgovora(), nova.getBrojUgovora())
                .polje("kartica", stara.getBrojKartice(), nova.getBrojKartice())
                .polje("ljekarsko uvjerenje", stara.isLjekarskoUvjerenje(), nova.isLjekarskoUvjerenje())
                .polje("fakultetsko uvjerenje", stara.isFakultetskoUvjerenje(), nova.isFakultetskoUvjerenje())
                .polje("bodovi", stara.getBodovi(), nova.getBodovi())
                .tekst("napomena", stara.getNapomena(), nova.getNapomena());
    }

    /** Bodovi kao na ekranu: dvije decimale, decimalni zarez (41,50). */
    static String bodovi(BigDecimal b) {
        return b.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    public Prijava getPrijava(Long prijavaId) {
        return prijavaDao.findById(prijavaId)
                .orElseThrow(() -> new PoslovnoPraviloException("Prijava više ne postoji u bazi."));
    }

    /**
     * Prijava zaključana do kraja tekuće transakcije (poziva se samo unutar {@code tx.inTransaction}).
     * Uplata i razduženje iste prijave tako čekaju jedno drugo, a ono drugo vidi već potvrđenu promjenu
     * (BUGOVI.md 11).
     */
    public Prijava zakljucajZaIzmjenu(Long prijavaId) {
        return prijavaDao.zakljucajZaIzmjenu(prijavaId)
                .orElseThrow(() -> new PoslovnoPraviloException("Prijava više ne postoji u bazi."));
    }

    public Optional<Prijava> getPrijava(Long studentId, Long godinaId) {
        return prijavaDao.findByStudentAndGodina(studentId, godinaId);
    }

    /** Sve prijave studenta, najnovija AG prva ("Ranije prijave" na kartici). */
    public List<Prijava> getPrijaveStudenta(Long studentId) {
        return prijavaDao.findByStudent(studentId);
    }

    public List<PrijavaStatusHistorija> getHistorija(Long prijavaId) {
        return historijaDao.findByPrijava(prijavaId);
    }

    /** Da li je broj ugovora već zauzet u toj AG; uvoz Excela time provjerava redove prije upisa. */
    public boolean postojiUgovor(Long godinaId, String brojUgovora) {
        return prijavaDao.existsBrojUgovora(godinaId, brojUgovora, null);
    }

    private void provjeriUgovor(Prijava p) {
        if (p.getBrojUgovora() != null
                && prijavaDao.existsBrojUgovora(p.getAkademskaGodinaId(), p.getBrojUgovora(), p.getId())) {
            throw new ValidacijaException(Map.of("brojUgovora",
                    "Ugovor " + p.getBrojUgovora() + " već postoji u ovoj akademskoj godini."));
        }
    }

    void pripremi(Prijava p) {
        p.setFakultet(StudentService.prazanUNull(p.getFakultet()));
        p.setGodinaStudijaCiklus(StudentService.prazanUNull(p.getGodinaStudijaCiklus()));
        p.setBrojUgovora(StudentService.prazanUNull(p.getBrojUgovora()));
        p.setBrojKartice(StudentService.prazanUNull(p.getBrojKartice()));
        p.setNapomena(StudentService.prazanUNull(p.getNapomena()));

        Map<String, String> g = new LinkedHashMap<>();
        if (p.getFakultet() != null && p.getFakultet().length() > 150) {
            g.put("fakultet", "Naziv fakulteta smije imati najviše 150 znakova.");
        }
        if (p.getGodinaStudijaCiklus() != null && p.getGodinaStudijaCiklus().length() > 20) {
            g.put("godinaStudijaCiklus", "Godina / ciklus smije imati najviše 20 znakova.");
        }
        if (p.getTrajanjeStudija() != null && (p.getTrajanjeStudija() < 1 || p.getTrajanjeStudija() > 8)) {
            g.put("trajanjeStudija", "Trajanje studija mora biti od 1 do 8 godina.");
        }
        if (p.getGodinaUpisa() != null && (p.getGodinaUpisa() < 1990 || p.getGodinaUpisa() > 2100)) {
            g.put("godinaUpisa", "Godina upisa mora biti između 1990 i 2100.");
        }
        if (p.getBrojUgovora() != null && p.getBrojUgovora().length() > 50) {
            g.put("brojUgovora", "Broj ugovora smije imati najviše 50 znakova.");
        }
        if (p.getBrojKartice() != null && p.getBrojKartice().length() > 20) {
            g.put("brojKartice", "Broj kartice smije imati najviše 20 znakova.");
        }
        if (p.getBodovi() != null && (p.getBodovi().signum() < 0 || p.getBodovi().compareTo(MAX_BODOVI) > 0)) {
            g.put("bodovi", "Bodovi moraju biti između 0 i 9999,99.");
        }
        if (p.getNapomena() != null && p.getNapomena().length() > 1000) {
            g.put("napomenaPrijave", "Napomena smije imati najviše 1000 znakova.");
        }
        if (!g.isEmpty()) {
            throw new ValidacijaException(g);
        }
    }
}
