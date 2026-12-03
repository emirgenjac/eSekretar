package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.PrijavaDao;
import ba.sczenica.esekretar.dao.PrijavaStatusHistorijaDao;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.PrijavaStatusHistorija;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.util.TransactionManager;
import java.math.BigDecimal;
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

    private final PrijavaDao prijavaDao;
    private final PrijavaStatusHistorijaDao historijaDao;
    private final TransactionManager tx;
    private final Supplier<Long> trenutniKorisnik;

    public PrijavaService(PrijavaDao prijavaDao, PrijavaStatusHistorijaDao historijaDao, TransactionManager tx,
                          Supplier<Long> trenutniKorisnik) {
        this.prijavaDao = Objects.requireNonNull(prijavaDao);
        this.historijaDao = Objects.requireNonNull(historijaDao);
        this.tx = Objects.requireNonNull(tx);
        this.trenutniKorisnik = Objects.requireNonNull(trenutniKorisnik);
    }

    /** Nova prijava je uvijek PRIJAVLJEN; jedna prijava po studentu u AG; ugovor jedinstven u AG. */
    public Long kreiraj(Prijava p) {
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
            historijaDao.insert(new PrijavaStatusHistorija(id, null, StatusPrijave.PRIJAVLJEN, NAPOMENA_UNOS,
                    trenutniKorisnik.get()));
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
            historijaDao.insert(new PrijavaStatusHistorija(prijavaId, stari, novi,
                    StudentService.prazanUNull(napomena), trenutniKorisnik.get()));
        });
    }

    public Prijava getPrijava(Long prijavaId) {
        return prijavaDao.findById(prijavaId)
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
