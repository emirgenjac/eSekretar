package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.dao.CijenaSmjestajaDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.AkademskaGodinaPregled;
import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.CijenaSmjestaja;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import ba.sczenica.esekretar.model.StatusAkademskeGodine;
import ba.sczenica.esekretar.util.TransactionManager;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Akademske godine (FR-04, UC-05): kreiranje, aktivna AG, mjeseci obračuna. */
public class AkademskaGodinaService {

    /** AG počinje u avgustu, septembru ili oktobru (8-10). */
    static final int PRVI_MJESEC_POCETKA = 8;
    static final int ZADNJI_MJESEC_POCETKA = 10;
    /** Razuman raspon godine početka: od 2000. do pet godina unaprijed. */
    static final int NAJRANIJA_GODINA = 2000;
    static final int NAJVISE_GODINA_UNAPRIJED = 5;

    private final AkademskaGodinaDao godinaDao;
    private final CijenaSmjestajaDao cijenaDao;
    private final CijenaService cijenaService;
    private final TransactionManager tx;
    private final Clock clock;
    private final Audit audit;

    public AkademskaGodinaService(AkademskaGodinaDao godinaDao, CijenaSmjestajaDao cijenaDao,
                                  CijenaService cijenaService, TransactionManager tx, Clock clock, Audit audit) {
        this.godinaDao = godinaDao;
        this.cijenaDao = cijenaDao;
        this.cijenaService = cijenaService;
        this.tx = tx;
        this.clock = clock;
        this.audit = Objects.requireNonNull(audit);
    }

    public AkademskaGodinaService(AkademskaGodinaDao godinaDao, CijenaSmjestajaDao cijenaDao,
                                  CijenaService cijenaService, TransactionManager tx, Clock clock) {
        this(godinaDao, cijenaDao, cijenaService, tx, clock, Audit.NISTA);
    }

    public AkademskaGodinaService(AkademskaGodinaDao godinaDao, CijenaSmjestajaDao cijenaDao,
                                  CijenaService cijenaService, TransactionManager tx) {
        this(godinaDao, cijenaDao, cijenaService, tx, Clock.systemDefaultZone());
    }

    /** Sve AG, najstarija prva. */
    public List<AkademskaGodina> getSve() {
        return godinaDao.findAll();
    }

    /** Aktivna AG; baza garantuje najviše jednu. */
    public AkademskaGodina getAktivna() {
        return godinaDao.findAktivna()
                .orElseThrow(() -> new PoslovnoPraviloException("Nije postavljena aktivna akademska godina."));
    }

    /** Redovi za ekran D06-08: AG, cijena, status i broj prijava. */
    public List<AkademskaGodinaPregled> getPregled() {
        List<AkademskaGodina> sve = godinaDao.findAll();
        AkademskaGodina aktivna = sve.stream().filter(AkademskaGodina::isAktivna).findFirst().orElse(null);
        Map<Long, CijenaSmjestaja> cijene = cijenaDao.findHistorija().stream()
                .collect(Collectors.toMap(CijenaSmjestaja::getAkademskaGodinaId, Function.identity()));
        Map<Long, Integer> prijave = godinaDao.countPrijavePoGodini();
        LocalDate danas = LocalDate.now(clock);
        List<AkademskaGodinaPregled> redovi = new ArrayList<>();
        for (AkademskaGodina g : sve) {
            redovi.add(new AkademskaGodinaPregled(g, cijene.get(g.getId()),
                    StatusAkademskeGodine.odredi(g, aktivna, danas), prijave.getOrDefault(g.getId(), 0)));
        }
        return redovi;
    }

    /** Prijedlog za dijalog "Nova akademska godina": godina nakon zadnje, 01.10. do 15.07. */
    public AkademskaGodina predloziNovu() {
        int godina = godinaDao.findAll().stream()
                .map(g -> g.getDatumOd().getYear() + 1)
                .max(Integer::compare)
                .orElse(LocalDate.now(clock).getYear());
        LocalDate od = LocalDate.of(godina, 10, 1);
        return new AkademskaGodina(AkademskaGodina.nazivZa(od), od, LocalDate.of(godina + 1, 7, 15));
    }

    /**
     * Kreira AG (neaktivnu). Naziv se računa iz datuma početka (npr. 2027/2028).
     *
     * @throws ValidacijaException      nedostaje datum ili je period pogrešan
     * @throws PoslovnoPraviloException AG s tim nazivom postoji ili se period preklapa s drugom AG
     */
    public Long kreiraj(AkademskaGodina g) {
        Map<String, String> greske = validiraj(g);
        if (!greske.isEmpty()) {
            throw new ValidacijaException(greske);
        }
        return tx.inTransaction(() -> upisi(g));
    }

    /** Kreira AG i odmah joj postavlja cijenu, u jednoj transakciji. */
    public Long kreirajSaCijenom(AkademskaGodina g, BigDecimal iznos, LocalDate datumOdluke, String brojOdluke) {
        Map<String, String> greske = validiraj(g);
        greske.putAll(cijenaService.validiraj(iznos, datumOdluke, brojOdluke));
        if (!greske.isEmpty()) {
            throw new ValidacijaException(greske);
        }
        return tx.inTransaction(() -> {
            Long id = upisi(g);
            cijenaService.postaviCijenu(id, iznos, datumOdluke, brojOdluke);
            return id;
        });
    }

    /**
     * Postavlja AG kao aktivnu, a dotadašnju aktivnu skida (jedna transakcija, TC-FR04-01).
     * Glavni prozor nakon toga treba osvježiti aktivnu AG u sesiji.
     *
     * @throws PoslovnoPraviloException AG ne postoji ili nema unesenu cijenu
     */
    public void postaviAktivnu(Long godinaId) {
        AkademskaGodina g = godinaDao.findById(godinaId)
                .orElseThrow(() -> new PoslovnoPraviloException("Akademska godina ne postoji."));
        if (g.isAktivna()) {
            return;
        }
        if (cijenaDao.findByGodina(godinaId).isEmpty()) {
            throw new PoslovnoPraviloException("Prije aktiviranja unesite cijenu smještaja za AG "
                    + g.getNaziv() + ".");
        }
        tx.inTransaction(() -> {
            godinaDao.postaviAktivnu(godinaId);
            audit.zabiljezi(AkcijaAudita.IZMJENA, PodrucjeAudita.AKADEMSKA_GODINA, godinaId,
                    "Aktivna akademska godina postavljena na " + g.getNaziv());
        });
    }

    /**
     * Briše AG zajedno s njenom cijenom. Dozvoljeno samo za neaktivnu AG bez prijava.
     */
    public void obrisi(Long godinaId) {
        AkademskaGodina g = godinaDao.findById(godinaId)
                .orElseThrow(() -> new PoslovnoPraviloException("Akademska godina ne postoji."));
        if (g.isAktivna()) {
            throw new PoslovnoPraviloException("Aktivna akademska godina se ne može obrisati.");
        }
        int prijava = godinaDao.countPrijavePoGodini().getOrDefault(godinaId, 0);
        if (prijava > 0) {
            throw new PoslovnoPraviloException("AG " + g.getNaziv() + " ima " + prijava
                    + " prijava i ne može se obrisati.");
        }
        tx.inTransaction(() -> {
            cijenaDao.deleteByGodina(godinaId);
            godinaDao.delete(godinaId);
            audit.zabiljezi(AkcijaAudita.BRISANJE, PodrucjeAudita.AKADEMSKA_GODINA, godinaId,
                    "Obrisana akademska godina " + g.getNaziv());
        });
    }

    /** Mjeseci obračuna aktivne AG, npr. [10, 11, 12, 1, 2, 3, 4, 5, 6, 7]. */
    public List<Integer> getMjeseciObracuna() {
        return mjeseciObracuna(getAktivna());
    }

    public List<Integer> getMjeseciObracuna(Long godinaId) {
        return mjeseciObracuna(godinaDao.findById(godinaId)
                .orElseThrow(() -> new PoslovnoPraviloException("Akademska godina ne postoji.")));
    }

    /** Svi kalendarski mjeseci koje period AG dodiruje, redom od početka. */
    public static List<Integer> mjeseciObracuna(AkademskaGodina g) {
        List<Integer> mjeseci = new ArrayList<>();
        YearMonth kraj = YearMonth.from(g.getDatumDo());
        for (YearMonth m = YearMonth.from(g.getDatumOd()); !m.isAfter(kraj); m = m.plusMonths(1)) {
            mjeseci.add(m.getMonthValue());
        }
        return mjeseci;
    }

    private Map<String, String> validiraj(AkademskaGodina g) {
        Map<String, String> greske = new LinkedHashMap<>();
        LocalDate od = g.getDatumOd();
        LocalDate kraj = g.getDatumDo();
        if (od == null) {
            greske.put("datumOd", "Unesite datum početka.");
        } else if (od.getMonthValue() < PRVI_MJESEC_POCETKA || od.getMonthValue() > ZADNJI_MJESEC_POCETKA) {
            greske.put("datumOd", "Akademska godina počinje u avgustu, septembru ili oktobru.");
        } else {
            int najkasnije = LocalDate.now(clock).getYear() + NAJVISE_GODINA_UNAPRIJED;
            if (od.getYear() < NAJRANIJA_GODINA || od.getYear() > najkasnije) {
                greske.put("datumOd", "Godina početka mora biti između " + NAJRANIJA_GODINA
                        + " i " + najkasnije + ".");
            }
        }
        if (kraj == null) {
            greske.put("datumDo", "Unesite datum kraja.");
        } else if (od != null) {
            LocalDate najkasnijiKraj = LocalDate.of(od.getYear() + 1, 7, 31);
            if (!kraj.isAfter(od)) {
                greske.put("datumDo", "Kraj akademske godine mora biti poslije početka.");
            } else if (!greske.containsKey("datumOd")
                    && (kraj.getYear() != najkasnijiKraj.getYear() || kraj.isAfter(najkasnijiKraj))) {
                greske.put("datumDo", "Akademska godina završava " + najkasnijiKraj.getYear()
                        + ". godine, najkasnije " + Izmjene.prikaz(najkasnijiKraj));
            }
        }
        return greske;
    }

    /**
     * Pozivati u transakciji. Prije provjere naziva i preklapanja zaključava sve AG, pa druga AG
     * kreirana u isto vrijeme čeka i onda vidi ovu (BUGOVI.md 9). Tabela nikad nije prazna jer
     * aktivna AG postoji od seeda i ne može se obrisati.
     */
    private Long upisi(AkademskaGodina g) {
        g.setNaziv(AkademskaGodina.nazivZa(g.getDatumOd()));
        g.setAktivna(false);
        godinaDao.zakljucajSve();
        if (godinaDao.findByNaziv(g.getNaziv()).isPresent()) {
            throw new PoslovnoPraviloException("Akademska godina " + g.getNaziv() + " već postoji.");
        }
        for (AkademskaGodina postojeca : godinaDao.findAll()) {
            if (!g.getDatumOd().isAfter(postojeca.getDatumDo()) && !postojeca.getDatumOd().isAfter(g.getDatumDo())) {
                throw new PoslovnoPraviloException("Period se preklapa s AG " + postojeca.getNaziv() + ".");
            }
        }
        Long id = godinaDao.insert(g);
        audit.zabiljezi(AkcijaAudita.DODAVANJE, PodrucjeAudita.AKADEMSKA_GODINA, id,
                "Dodana akademska godina " + g.getNaziv() + " (" + Izmjene.prikaz(g.getDatumOd()) + " - "
                        + Izmjene.prikaz(g.getDatumDo()) + ")");
        return id;
    }
}
