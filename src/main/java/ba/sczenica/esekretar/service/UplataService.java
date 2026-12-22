package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.dao.UplataDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.Boravak;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.MjesecUplate;
import ba.sczenica.esekretar.model.Mjeseci;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import ba.sczenica.esekretar.model.SazetakDugovanja;
import ba.sczenica.esekretar.model.StanjeMjeseca;
import ba.sczenica.esekretar.model.Uplata;
import ba.sczenica.esekretar.util.TransactionManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Uplate i dugovanja (FR-12, UML D-03): matrica (D06-05), unos (D06-06), dugovanja (D06-07) i
 * NOT pravilo "neplaćen prethodni mjesec" (FR-18).
 *
 * <p>Pravila: jedna uplata po mjesecu (bez rata), samo mjeseci X..VII, samo mjesec u kojem je student bio
 * (ili će biti) u domu; iznos uplate mora biti tačno cijena AG prijave (bez djelimičnih uplata i preplata).
 * Obračun: {@link ObracunUplata}.
 */
public class UplataService {

    /** Isto kao {@code notifikacija.tip} iz V1__init.sql. */
    public static final String KLJUC_NEPLACEN = "NEPLACEN_MJESEC";

    static final BigDecimal MAX_IZNOS = new BigDecimal("9999.99");
    private static final int MAX_PRIZNANICA = 50;
    private static final int MAX_NAPOMENA = 500;
    private static final int IMENA_U_OBAVIJESTI = 5;
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy.");
    private static final Logger log = LoggerFactory.getLogger(UplataService.class);

    private final UplataDao uplataDao;
    private final AkademskaGodinaDao godinaDao;
    private final CijenaService cijenaService;
    private final PrijavaService prijavaService;
    private final TransactionManager tx;
    private final Supplier<Long> trenutniKorisnik;
    private final ObjavaBezPonavljanja notifikacije;
    private final Clock sat;
    private final Audit audit;

    public UplataService(UplataDao uplataDao, AkademskaGodinaDao godinaDao, CijenaService cijenaService,
                         PrijavaService prijavaService, TransactionManager tx, Supplier<Long> trenutniKorisnik,
                         NotifikacijaObjava notifikacije, Clock sat) {
        this(uplataDao, godinaDao, cijenaService, prijavaService, tx, trenutniKorisnik, notifikacije, sat,
                Audit.NISTA);
    }

    public UplataService(UplataDao uplataDao, AkademskaGodinaDao godinaDao, CijenaService cijenaService,
                         PrijavaService prijavaService, TransactionManager tx, Supplier<Long> trenutniKorisnik,
                         NotifikacijaObjava notifikacije, Clock sat, Audit audit) {
        this.uplataDao = Objects.requireNonNull(uplataDao);
        this.godinaDao = Objects.requireNonNull(godinaDao);
        this.cijenaService = Objects.requireNonNull(cijenaService);
        this.prijavaService = Objects.requireNonNull(prijavaService);
        this.tx = Objects.requireNonNull(tx);
        this.trenutniKorisnik = Objects.requireNonNull(trenutniKorisnik);
        // Provjera ide poslije svake uplate; ista poruka se ne objavljuje ponovo (BUGOVI.md 25).
        this.notifikacije = new ObjavaBezPonavljanja(notifikacije);
        this.sat = Objects.requireNonNull(sat);
        this.audit = Objects.requireNonNull(audit);
    }

    public LocalDate danas() {
        return LocalDate.now(sat);
    }

    // --- čitanje ---

    /** Matrica po UML-u: sve prijave AG koje imaju smještaj, stanje na danas. */
    public List<KarticaUplata> getMatrica(Long godinaId) {
        return getMatrica(godinaId, danas());
    }

    /** Sve prijave AG koje imaju (ili su imale) smještaj, po prezimenu i imenu. */
    public List<KarticaUplata> getMatrica(Long godinaId, LocalDate stanjeNa) {
        Objects.requireNonNull(godinaId, "godinaId");
        AkademskaGodina ag = godina(godinaId);
        BigDecimal cijena = cijenaService.getCijena(godinaId);
        Map<Long, List<Boravak>> boravci = new LinkedHashMap<>();
        for (Boravak b : uplataDao.findBoravci(godinaId)) {
            boravci.computeIfAbsent(b.prijavaId(), k -> new ArrayList<>()).add(b);
        }
        Map<Long, List<Uplata>> uplate = uplataDao.findByGodina(godinaId).stream()
                .collect(Collectors.groupingBy(Uplata::getPrijavaId));
        List<KarticaUplata> lista = new ArrayList<>();
        boravci.forEach((prijavaId, b) -> lista.add(ObracunUplata.obracunaj(ag, cijena, b,
                uplate.getOrDefault(prijavaId, List.of()), stanjeNa)));
        return lista;
    }

    /** Dužnici po UML-u, stanje na danas. */
    public List<KarticaUplata> getDugovanja(Long godinaId) {
        return getDugovanja(godinaId, danas(), false);
    }

    /** Samo prijave s dugom, najveći dug prvi (D06-07). */
    public List<KarticaUplata> getDugovanja(Long godinaId, LocalDate stanjeNa, boolean samoAktivni) {
        return getMatrica(godinaId, stanjeNa).stream()
                .filter(KarticaUplata::isDuznik)
                .filter(k -> !samoAktivni || k.aktivan())
                .sorted(Comparator.comparing(KarticaUplata::dug).reversed()
                        .thenComparing(KarticaUplata::punoIme))
                .toList();
    }

    /** Razduženi s uplatama za mjesece poslije razduženja (preplata za povrat), po prezimenu i imenu. */
    public List<KarticaUplata> getZaPovrat(Long godinaId, LocalDate stanjeNa) {
        return getMatrica(godinaId, stanjeNa).stream()
                .filter(KarticaUplata::imaZaPovrat)
                .sorted(Comparator.comparing(KarticaUplata::punoIme))
                .toList();
    }

    /**
     * Uplate koje bi postale preplata kad bi se student razdužio na {@code datumRazduzenja}: uplate za mjesece
     * koji počinju poslije tog dana. Prazno ako prijava nema smještaj.
     */
    public List<MjesecUplate> getUplatePoslijeRazduzenja(Long prijavaId, LocalDate datumRazduzenja) {
        Objects.requireNonNull(datumRazduzenja, "datumRazduzenja");
        return getKarticaAkoImaSmjestaj(prijavaId).map(k -> k.uplatePoslije(datumRazduzenja)).orElse(List.of());
    }

    /** Kartice na vrhu ekrana dugovanja; "naplaćeno" = uplate s datumom u mjesecu dana {@code stanjeNa}. */
    public SazetakDugovanja getSazetak(Long godinaId, List<KarticaUplata> duznici, LocalDate stanjeNa) {
        YearMonth mjesec = YearMonth.from(stanjeNa);
        BigDecimal ukupno = duznici.stream().map(KarticaUplata::dug).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal naplaceno = uplataDao.zbirUplacenog(godinaId, mjesec.atDay(1), stanjeNa);
        return new SazetakDugovanja(duznici.size(), ukupno, mjesec, naplaceno);
    }

    /** Kartica jedne prijave (desna strana dijaloga unosa, razduženje). */
    public KarticaUplata getKartica(Long prijavaId, LocalDate stanjeNa) {
        Objects.requireNonNull(prijavaId, "prijavaId");
        Long godinaId = prijavaService.getPrijava(prijavaId).getAkademskaGodinaId();
        List<Boravak> boravci = uplataDao.findBoravciPrijave(prijavaId);
        if (boravci.isEmpty()) {
            throw new PoslovnoPraviloException("Student nema smještaj u ovoj akademskoj godini, pa nema ni uplata.");
        }
        return ObracunUplata.obracunaj(godina(godinaId), cijenaService.getCijena(godinaId), boravci,
                uplataDao.findByPrijava(prijavaId), stanjeNa);
    }

    /** Dug prijave na danas; prazno ako prijava nema smještaj. */
    public Optional<KarticaUplata> getKarticaAkoImaSmjestaj(Long prijavaId) {
        if (uplataDao.findBoravciPrijave(prijavaId).isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(getKartica(prijavaId, danas()));
    }

    /** Iznos koji dijalog predlaže: cijena AG prijave (TC-FR12-09). */
    public BigDecimal getPredlozeniIznos(Long prijavaId) {
        return cijenaService.getCijena(prijavaService.getPrijava(prijavaId).getAkademskaGodinaId());
    }

    /** Cijena AG po mjesecu; uvoz Excela njome provjerava uplate prije upisa. */
    public BigDecimal getCijena(Long godinaId) {
        return cijenaService.getCijena(godinaId);
    }

    public Optional<Uplata> getUplata(Long prijavaId, int mjesec) {
        return uplataDao.findByPrijavaAndMjesec(prijavaId, mjesec);
    }

    // --- izmjene ---

    /** Unos po UML-u. */
    public Long evidentiraj(Long prijavaId, int mjesec, BigDecimal iznos, LocalDate datum) {
        return evidentiraj(prijavaId, mjesec, iznos, datum, null, null);
    }

    /** Nova uplata za mjesec. Ako uplata za taj mjesec već postoji, odbija se (nema rata, TC-FR12-02). */
    public Long evidentiraj(Long prijavaId, int mjesec, BigDecimal iznos, LocalDate datum,
                            String brojPriznanice, String napomena) {
        Objects.requireNonNull(prijavaId, "prijavaId");
        provjeriMjesec(mjesec);
        Uplata u = new Uplata(prijavaId, mjesec, iznos, datum);
        u.setBrojPriznanice(prazanUNull(brojPriznanice));
        u.setNapomena(prazanUNull(napomena));
        validiraj(u);
        Long id = tx.inTransaction(() -> {
            // Razduženje iste prijave čeka (ili mi čekamo njega), pa boravak ispod je uvijek potvrđeno stanje.
            prijavaService.zakljucajZaIzmjenu(prijavaId);
            KarticaUplata kartica = getKartica(prijavaId, danas());
            MjesecUplate m = kartica.mjesec(mjesec);
            if (m == null || !m.imaObavezu()) {
                throw new PoslovnoPraviloException("Student nije bio u domu u mjesecu " + Mjeseci.rimski(mjesec)
                        + boravakOpis(kartica) + ", pa se za taj mjesec ne unosi uplata.");
            }
            provjeriCijenu(u, kartica.cijena());
            uplataDao.findByPrijavaAndMjesec(prijavaId, mjesec).ifPresent(postojeca -> {
                throw new PoslovnoPraviloException("Za " + Mjeseci.rimski(mjesec) + " već postoji uplata ("
                        + postojeca.getIznos().toPlainString().replace('.', ',') + " KM, "
                        + DATUM.format(postojeca.getDatumUplate()) + "). Jedan mjesec ima jednu uplatu; "
                        + "izmijenite postojeću.");
            });
            u.setKorisnikId(trenutniKorisnik.get());
            Long novaId = uplataDao.insert(u);
            audit.zabiljezi(AkcijaAudita.DODAVANJE, PodrucjeAudita.UPLATA, novaId,
                    audit.studentPrijave(prijavaId) + ": " + opisUplate(u));
            return novaId;
        });
        osvjeziObavijestTiho();
        return id;
    }

    /** Izmjena iznosa, datuma, priznanice i napomene. Prijava i mjesec se ne mijenjaju. */
    public void izmijeni(Uplata izmjena) {
        Objects.requireNonNull(izmjena, "uplata");
        Objects.requireNonNull(izmjena.getId(), "id");
        izmjena.setBrojPriznanice(prazanUNull(izmjena.getBrojPriznanice()));
        izmjena.setNapomena(prazanUNull(izmjena.getNapomena()));
        validiraj(izmjena);
        tx.inTransaction(() -> {
            Uplata postojeca = uplataDao.findById(izmjena.getId())
                    .orElseThrow(() -> new PoslovnoPraviloException("Uplata više ne postoji u bazi."));
            if (postojeca.getMjesec() != izmjena.getMjesec()
                    || !postojeca.getPrijavaId().equals(izmjena.getPrijavaId())) {
                throw new ValidacijaException("Student i mjesec uplate se ne mijenjaju. Obrišite uplatu i unesite novu.");
            }
            provjeriCijenu(izmjena, getPredlozeniIznos(postojeca.getPrijavaId()));
            izmjena.setKorisnikId(trenutniKorisnik.get());
            uplataDao.update(izmjena);
            audit.zabiljezi(AkcijaAudita.IZMJENA, PodrucjeAudita.UPLATA, izmjena.getId(), new Izmjene()
                    .polje("iznos", postojeca.getIznos(), izmjena.getIznos())
                    .polje("datum", postojeca.getDatumUplate(), izmjena.getDatumUplate())
                    .polje("priznanica", postojeca.getBrojPriznanice(), izmjena.getBrojPriznanice())
                    .tekst("napomena", postojeca.getNapomena(), izmjena.getNapomena())
                    .opis(audit.studentPrijave(postojeca.getPrijavaId()) + ": izmijenjena uplata za "
                            + Mjeseci.rimski(postojeca.getMjesec())));
        });
        osvjeziObavijestTiho();
    }

    public void obrisi(Long uplataId) {
        Objects.requireNonNull(uplataId, "uplataId");
        tx.inTransaction(() -> {
            Uplata u = uplataDao.findById(uplataId)
                    .orElseThrow(() -> new PoslovnoPraviloException("Uplata više ne postoji u bazi."));
            String student = audit.studentPrijave(u.getPrijavaId());
            uplataDao.delete(uplataId);
            audit.zabiljezi(AkcijaAudita.BRISANJE, PodrucjeAudita.UPLATA, uplataId,
                    student + ": obrisana " + opisUplate(u));
        });
        osvjeziObavijestTiho();
    }

    /** "uplata za XI, 165,00 KM, 05.11.2026., priznanica PR-1" za historiju promjena. */
    private static String opisUplate(Uplata u) {
        return "uplata za " + Mjeseci.rimski(u.getMjesec()) + ", " + Izmjene.prikaz(u.getIznos()) + " KM, "
                + DATUM.format(u.getDatumUplate())
                + (u.getBrojPriznanice() == null ? "" : ", priznanica " + u.getBrojPriznanice());
    }

    // --- FR-18 ---

    /**
     * NOT pravilo: objavi jednu obavijest ako neko u aktivnoj AG nije platio prethodni mjesec (a bio je u domu),
     * inače je ukloni (TC-FR18-01). Ista obavijest se ne duplira (NotifikacijaService po ključu).
     *
     * @return broj studenata koji nisu platili prethodni mjesec
     */
    public int provjeriNeplacenPrethodniMjesec() {
        Optional<AkademskaGodina> aktivna = godinaDao.findAktivna();
        YearMonth prethodni = YearMonth.from(danas()).minusMonths(1);
        if (aktivna.isEmpty() || !ObracunUplata.mjeseci(aktivna.get()).contains(prethodni)) {
            notifikacije.ukloni(KLJUC_NEPLACEN);
            return 0;
        }
        List<String> imena = getMatrica(aktivna.get().getId(), danas()).stream()
                .filter(k -> {
                    MjesecUplate m = k.mjesec(prethodni.getMonthValue());
                    return m != null && m.stanje() == StanjeMjeseca.NEPLACENO;
                })
                .map(KarticaUplata::punoIme)
                .toList();
        if (imena.isEmpty()) {
            notifikacije.ukloni(KLJUC_NEPLACEN);
            return 0;
        }
        String spisak = String.join(", ", imena.subList(0, Math.min(IMENA_U_OBAVIJESTI, imena.size())));
        if (imena.size() > IMENA_U_OBAVIJESTI) {
            spisak += " i još " + (imena.size() - IMENA_U_OBAVIJESTI);
        }
        String poruka = Mjeseci.rimski(prethodni) + " nije platilo " + imena.size() + " "
                + (imena.size() == 1 ? "student" : "studenata") + ": " + spisak + ". Detalji: Uplate → Dugovanja.";
        notifikacije.objavi(KLJUC_NEPLACEN, "Neplaćen prethodni mjesec", poruka);
        return imena.size();
    }

    /** Poslije vraćanja backupa: sljedeća provjera ponovo upiše ili ukloni obavijest u vraćenoj bazi. */
    public void zaboraviObjavljeno() {
        notifikacije.zaboravi();
    }

    /** Poslije izmjene uplata: greška obavijesti ne smije pokvariti snimljenu uplatu. */
    private void osvjeziObavijestTiho() {
        try {
            provjeriNeplacenPrethodniMjesec();
        } catch (RuntimeException e) {
            log.warn("Provjera neplaćenog mjeseca nije uspjela", e);
        }
    }

    // --- pomoćne ---

    private AkademskaGodina godina(Long godinaId) {
        return godinaDao.findById(godinaId)
                .orElseThrow(() -> new PoslovnoPraviloException("Akademska godina ne postoji."));
    }

    private static void provjeriMjesec(int mjesec) {
        if (mjesec < 1 || mjesec > 12 || mjesec == 8 || mjesec == 9) {
            throw new ValidacijaException(Map.of("mjesec",
                    "Uplata se unosi samo za mjesece X–VII (za VIII i IX nema uplate)."));
        }
    }

    private void validiraj(Uplata u) {
        Map<String, String> greske = new LinkedHashMap<>();
        BigDecimal iznos = u.getIznos();
        if (iznos == null) {
            greske.put("iznos", "Unesite iznos uplate.");
        } else if (iznos.signum() <= 0) {
            greske.put("iznos", "Iznos mora biti veći od nule.");
        } else if (iznos.compareTo(MAX_IZNOS) > 0) {
            greske.put("iznos", "Iznos je prevelik (najviše 9.999,99 KM).");
        } else if (iznos.stripTrailingZeros().scale() > 2) {
            greske.put("iznos", "Iznos može imati najviše dvije decimale.");
        }
        if (u.getDatumUplate() == null) {
            greske.put("datum", "Unesite datum uplate.");
        } else if (u.getDatumUplate().isAfter(danas())) {
            greske.put("datum", "Datum uplate ne može biti u budućnosti.");
        }
        if (u.getBrojPriznanice() != null && u.getBrojPriznanice().length() > MAX_PRIZNANICA) {
            greske.put("priznanica", "Broj priznanice može imati najviše " + MAX_PRIZNANICA + " znakova.");
        }
        if (u.getNapomena() != null && u.getNapomena().length() > MAX_NAPOMENA) {
            greske.put("napomena", "Napomena može imati najviše " + MAX_NAPOMENA + " znakova.");
        }
        if (!greske.isEmpty()) {
            throw new ValidacijaException(greske);
        }
        if (iznos != null) {
            u.setIznos(iznos.setScale(2));
        }
    }

    /** Bez rata (SRS): uplata za mjesec je tačno cijena AG prijave, ni manje ni više. */
    private static void provjeriCijenu(Uplata u, BigDecimal cijena) {
        if (u.getIznos().compareTo(cijena) != 0) {
            throw new ValidacijaException(Map.of("iznos", "Uplata za " + Mjeseci.rimski(u.getMjesec())
                    + " mora biti tačno " + Izmjene.prikaz(cijena) + " KM (cijena smještaja za ovu akademsku "
                    + "godinu). Djelimične uplate i preplate se ne unose."));
        }
    }

    private static String boravakOpis(KarticaUplata k) {
        String od = DATUM.format(k.datumZaduzenja());
        return k.aktivan() ? " (zadužen " + od + ")" : " (u domu " + od + " – " + DATUM.format(k.datumRazduzenja()) + ")";
    }

    private static String prazanUNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
