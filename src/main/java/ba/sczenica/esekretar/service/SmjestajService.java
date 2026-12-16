package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.dao.SmjestajDao;
import ba.sczenica.esekretar.dao.SobaDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.KandidatZaSmjestaj;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.RazlogRazduzenja;
import ba.sczenica.esekretar.model.Smjestaj;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.util.TransactionManager;

import java.text.Collator;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Smještaj: zaduženje, premještaj i razduženje sobe (FR-09, UML D-03, dijagram stanja prijave).
 *
 * <p>Pravila:
 * <ul>
 *   <li>zadužuje se prijava PRIJAVLJEN (prelazi u PRIMLJEN) ili PRIMLJEN bez aktivnog smještaja;
 *       lista čekanja ide preko "Primi" (M-03), koji prvo postavi PRIMLJEN pa zove {@link #zaduzi};</li>
 *   <li>soba mora biti aktivna i imati slobodno mjesto; prazna prima oba spola,
 *       zauzeta samo spol onih koji već stanuju;</li>
 *   <li>datum je u periodu AG prijave; razduženje i premještaj ne mogu biti prije zaduženja
 *       ni poslije današnjeg dana (unose se na dan stvarnog iseljenja/premještaja);</li>
 *   <li>premještaj = jedna transakcija (stari smještaj razlog PREMJESTAJ + novi), status ostaje PRIMLJEN;</li>
 *   <li>razduženje (iseljenje, kraj AG, ostalo) zatvara smještaj i prijavu prebacuje u ISELJEN.</li>
 * </ul>
 * Soba se zaključava (SELECT ... FOR UPDATE) prije provjere kapaciteta, pa dva istovremena
 * zaduženja ne mogu prepuniti sobu. Prije sobe se zaključava prijava, pa promjene smještaja i uplate
 * iste prijave idu jedna za drugom.
 */
public class SmjestajService {

    private static final int MAX_NAPOMENA = 500;
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy.");
    private static final Collator BOSANSKI = Collator.getInstance(Locale.forLanguageTag("bs"));
    /** Isti red kao u upitu: prezime, ime, pa prijava. */
    private static final Comparator<KandidatZaSmjestaj> PO_IMENU =
            Comparator.comparing(KandidatZaSmjestaj::prezime, BOSANSKI)
                    .thenComparing(KandidatZaSmjestaj::ime, BOSANSKI)
                    .thenComparing(KandidatZaSmjestaj::prijavaId);

    private final SmjestajDao smjestajDao;
    private final SobaDao sobaDao;
    private final AkademskaGodinaDao godinaDao;
    private final PrijavaService prijavaService;
    private final TransactionManager tx;
    private final Supplier<Long> trenutniKorisnik;
    private final Audit audit;
    private final Clock sat;

    public SmjestajService(SmjestajDao smjestajDao, SobaDao sobaDao, AkademskaGodinaDao godinaDao,
                           PrijavaService prijavaService, TransactionManager tx, Supplier<Long> trenutniKorisnik) {
        this(smjestajDao, sobaDao, godinaDao, prijavaService, tx, trenutniKorisnik, Audit.NISTA);
    }

    public SmjestajService(SmjestajDao smjestajDao, SobaDao sobaDao, AkademskaGodinaDao godinaDao,
                           PrijavaService prijavaService, TransactionManager tx, Supplier<Long> trenutniKorisnik,
                           Audit audit) {
        this(smjestajDao, sobaDao, godinaDao, prijavaService, tx, trenutniKorisnik, audit, Clock.systemDefaultZone());
    }

    public SmjestajService(SmjestajDao smjestajDao, SobaDao sobaDao, AkademskaGodinaDao godinaDao,
                           PrijavaService prijavaService, TransactionManager tx, Supplier<Long> trenutniKorisnik,
                           Audit audit, Clock sat) {
        this.smjestajDao = Objects.requireNonNull(smjestajDao);
        this.sobaDao = Objects.requireNonNull(sobaDao);
        this.godinaDao = Objects.requireNonNull(godinaDao);
        this.prijavaService = Objects.requireNonNull(prijavaService);
        this.tx = Objects.requireNonNull(tx);
        this.trenutniKorisnik = Objects.requireNonNull(trenutniKorisnik);
        this.audit = Objects.requireNonNull(audit);
        this.sat = Objects.requireNonNull(sat);
    }

    /** Zaduženje po UML-u. */
    public Long zaduzi(Long prijavaId, Long sobaId, LocalDate datum) {
        return zaduzi(prijavaId, sobaId, datum, null, null);
    }

    /**
     * Zaduženje iz dijaloga D06-03. Broj kartice (ako je upisan i promijenjen) se snima na prijavu
     * u istoj transakciji.
     *
     * @return id novog smještaja
     */
    public Long zaduzi(Long prijavaId, Long sobaId, LocalDate datum, String brojKartice, String napomena) {
        Objects.requireNonNull(prijavaId, "prijavaId");
        if (sobaId == null) {
            throw new ValidacijaException("Izaberite sobu.");
        }
        String nap = napomena(napomena);
        String kartica = prazanUNull(brojKartice);
        return tx.inTransaction(() -> {
            Prijava p = prijavaService.zakljucajZaIzmjenu(prijavaId);
            provjeriDaSeMozeZaduziti(p);
            smjestajDao.findAktivni(prijavaId).ifPresent(s -> {
                throw new PoslovnoPraviloException("Student je već zadužen u sobi " + brojSobe(s.getSobaId())
                        + ". Koristite \"Premjesti\".");
            });
            provjeriDatumUAg(datum, p, "zaduženja");
            Soba soba = sobaDao.zakljucajZaIzmjenu(sobaId);
            provjeriSobu(soba, prijavaId);

            if (kartica != null && !kartica.equals(p.getBrojKartice())) {
                p.setBrojKartice(kartica);
                prijavaService.izmijeni(p);
            }
            Long id = smjestajDao.insert(new Smjestaj(prijavaId, sobaId, datum, nap, trenutniKorisnik.get()));
            if (p.getStatus() == StatusPrijave.PRIJAVLJEN) {
                prijavaService.promijeniStatus(prijavaId, StatusPrijave.PRIMLJEN,
                        "Zaduženje sobe " + soba.getBroj());
            }
            audit.zabiljezi(AkcijaAudita.ZADUZENJE, PodrucjeAudita.SMJESTAJ, id,
                    audit.studentPrijave(prijavaId) + ": soba " + soba.getBroj() + " od " + DATUM.format(datum)
                            + (nap == null ? "" : " (" + nap + ")"));
            return id;
        });
    }

    /** Premještaj po UML-u. */
    public void premjesti(Long prijavaId, Long novaSobaId, LocalDate datum) {
        premjesti(prijavaId, novaSobaId, datum, null);
    }

    /** Premještaj: stari smještaj se razduži (PREMJESTAJ) i otvori novi, isti datum, jedna transakcija. */
    public void premjesti(Long prijavaId, Long novaSobaId, LocalDate datum, String napomena) {
        Objects.requireNonNull(prijavaId, "prijavaId");
        if (novaSobaId == null) {
            throw new ValidacijaException("Izaberite novu sobu.");
        }
        String nap = napomena(napomena);
        tx.inTransaction(() -> {
            // Prvo prijava, pa sobe: isti red kao kod zaduženja, pa nema zaglavljivanja.
            Prijava p = prijavaService.zakljucajZaIzmjenu(prijavaId);
            Smjestaj stari = aktivni(prijavaId);
            if (stari.getSobaId().equals(novaSobaId)) {
                throw new ValidacijaException("Student je već u toj sobi. Izaberite drugu sobu.");
            }
            provjeriDatumUAg(datum, p, "premještaja");
            provjeriNijePrijeZaduzenja(datum, stari, "premještaja");
            provjeriNijeUBuducnosti(datum, "premještaja");

            // Obje sobe zaključavamo uvijek istim redom (manji id prvi), da se dva premještaja ne zaglave.
            Long prva = Math.min(stari.getSobaId(), novaSobaId);
            Long druga = Math.max(stari.getSobaId(), novaSobaId);
            Soba s1 = sobaDao.zakljucajZaIzmjenu(prva);
            Soba s2 = sobaDao.zakljucajZaIzmjenu(druga);
            Soba nova = s1.getId().equals(novaSobaId) ? s1 : s2;
            provjeriSobu(nova, prijavaId);

            Soba staraSoba = s1.getId().equals(novaSobaId) ? s2 : s1;
            smjestajDao.razduzi(stari.getId(), datum, RazlogRazduzenja.PREMJESTAJ);
            Long noviId = smjestajDao.insert(new Smjestaj(prijavaId, novaSobaId, datum, nap, trenutniKorisnik.get()));
            audit.zabiljezi(AkcijaAudita.PREMJESTAJ, PodrucjeAudita.SMJESTAJ, noviId,
                    audit.studentPrijave(prijavaId) + ": soba " + staraSoba.getBroj() + " → " + nova.getBroj()
                            + " od " + DATUM.format(datum) + (nap == null ? "" : " (" + nap + ")"));
        });
    }

    /** Razduženje po UML-u. */
    public void razduzi(Long prijavaId, LocalDate datum, RazlogRazduzenja razlog) {
        razduzi(prijavaId, datum, razlog, null);
    }

    /**
     * Razduženje (D06-04): zatvara smještaj i prijavu prebacuje u ISELJEN. Napomena ide u historiju statusa.
     * Za premještaj se koristi {@link #premjesti}.
     */
    public void razduzi(Long prijavaId, LocalDate datum, RazlogRazduzenja razlog, String napomena) {
        Objects.requireNonNull(prijavaId, "prijavaId");
        if (razlog == null) {
            throw new ValidacijaException("Izaberite razlog razduženja.");
        }
        if (razlog == RazlogRazduzenja.PREMJESTAJ) {
            throw new ValidacijaException("Za premještaj u drugu sobu koristite \"Premjesti\".");
        }
        String nap = napomena(napomena);
        tx.inTransaction(() -> {
            // Uplata iste prijave čeka na ovo razduženje (BUGOVI.md 11).
            Prijava p = prijavaService.zakljucajZaIzmjenu(prijavaId);
            Smjestaj s = aktivni(prijavaId);
            provjeriNijePrijeZaduzenja(datum, s, "razduženja");
            provjeriDatumUAg(datum, p, "razduženja");
            provjeriNijeUBuducnosti(datum, "razduženja");
            smjestajDao.razduzi(s.getId(), datum, razlog);
            audit.zabiljezi(AkcijaAudita.RAZDUZENJE, PodrucjeAudita.SMJESTAJ, s.getId(),
                    audit.studentPrijave(prijavaId) + ": soba " + brojSobe(s.getSobaId()) + ", "
                            + DATUM.format(datum) + " (" + razlog.getNaziv() + ")"
                            + (nap == null ? "" : ", " + nap));
            if (p.getStatus() == StatusPrijave.PRIMLJEN) {
                String opis = "Razduženje (" + razlog.getNaziv() + ")";
                prijavaService.promijeniStatus(prijavaId, StatusPrijave.ISELJEN,
                        nap == null ? opis : opis + ": " + nap);
            }
        });
    }

    /** Aktivni smještaj prijave, ako postoji. */
    public Optional<Smjestaj> getAktivni(Long prijavaId) {
        return smjestajDao.findAktivni(prijavaId);
    }

    /** Svi smještaji prijave (historija), po datumu zaduženja. */
    public List<Smjestaj> getHistorija(Long prijavaId) {
        return smjestajDao.findByPrijava(prijavaId);
    }

    /**
     * Ko se može zadužiti u sobu. {@code spol} je spol trenutnih stanara; null znači prazna soba
     * i prima oba spola.
     */
    public List<KandidatZaSmjestaj> getKandidati(Long godinaId, Spol spol) {
        Objects.requireNonNull(godinaId, "godinaId");
        return smjestajDao.findKandidati(godinaId, spol);
    }

    /** Stari ulaz preko tipa sobe. Zaduženje ga više ne koristi. */
    public List<KandidatZaSmjestaj> getKandidati(Long godinaId, TipSobe tip) {
        return getKandidati(godinaId, spolZa(Objects.requireNonNull(tip, "tip")));
    }

    /**
     * Ko se može zadužiti u sobu u AG (izbor u dijalogu zaduženja). Prazna soba prima oba spola,
     * soba sa stanarima samo njihov spol. Soba se čita ponovo, ne iz starog prikaza.
     */
    public List<KandidatZaSmjestaj> getKandidati(Long godinaId, Long sobaId) {
        Objects.requireNonNull(godinaId, "godinaId");
        Objects.requireNonNull(sobaId, "sobaId");
        PopunjenostSobe soba = sobaDao.findPopunjenost(sobaId)
                .orElseThrow(() -> new PoslovnoPraviloException("Soba više ne postoji u bazi."));
        List<KandidatZaSmjestaj> kandidati = new ArrayList<>();
        for (Spol spol : Spol.values()) {
            if (soba.prima(spol)) {
                kandidati.addAll(smjestajDao.findKandidati(godinaId, spol));
            }
        }
        kandidati.sort(PO_IMENU);
        return kandidati;
    }

    /** Spol studenta čija je prijava (npr. za izbor sobe kod premještaja). */
    public Spol getSpolStudenta(Long prijavaId) {
        return smjestajDao.findSpolStudenta(Objects.requireNonNull(prijavaId, "prijavaId"))
                .orElseThrow(() -> new PoslovnoPraviloException("Prijava više ne postoji u bazi."));
    }

    public static Spol spolZa(TipSobe tip) {
        return tip == TipSobe.MUSKA ? Spol.M : Spol.Z;
    }

    /** Tip sobe u koju se smije zadužiti student datog spola. */
    public static TipSobe tipZa(Spol spol) {
        return spol == Spol.M ? TipSobe.MUSKA : TipSobe.ZENSKA;
    }

    private void provjeriDaSeMozeZaduziti(Prijava p) {
        switch (p.getStatus()) {
            case PRIJAVLJEN, PRIMLJEN -> { }
            case LISTA_CEKANJA -> throw new PoslovnoPraviloException(
                    "Student je na listi čekanja. Zaduženje ide preko \"Primi\" na listi čekanja.");
            case ODBIJEN -> throw new PoslovnoPraviloException("Prijava je odbijena i ne može se zadužiti soba.");
            case ISELJEN -> throw new PoslovnoPraviloException(
                    "Student je već iseljen u ovoj akademskoj godini i ne može se ponovo zadužiti.");
        }
    }

    private void provjeriSobu(Soba soba, Long prijavaId) {
        if (!soba.getStatus().uUpotrebi()) {
            throw new PoslovnoPraviloException("Soba " + soba.getBroj() + " nije u upotrebi ("
                    + soba.getStatus().getNaziv() + ").");
        }
        Spol spol = smjestajDao.findSpolStudenta(prijavaId)
                .orElseThrow(() -> new PoslovnoPraviloException("Prijava više ne postoji u bazi."));
        List<Spol> uSobi = smjestajDao.findSpoloviStanara(soba.getId());
        if (uSobi.size() > 1 || (uSobi.size() == 1 && uSobi.getFirst() != spol)) {
            throw new PoslovnoPraviloException("U sobi " + soba.getBroj()
                    + " već stanuju studenti drugog spola. U istu sobu ne može student spola "
                    + spol.getOznaka() + ".");
        }
        int zauzeto = smjestajDao.brojAktivnih(soba.getId());
        if (zauzeto >= soba.getKapacitet()) {
            throw new PoslovnoPraviloException("Soba " + soba.getBroj() + " je puna (" + zauzeto + "/"
                    + soba.getKapacitet() + ").");
        }
    }

    private void provjeriDatumUAg(LocalDate datum, Prijava p, String sta) {
        if (datum == null) {
            throw new ValidacijaException("Datum " + sta + " je obavezan.");
        }
        AkademskaGodina ag = godinaDao.findById(p.getAkademskaGodinaId())
                .orElseThrow(() -> new PoslovnoPraviloException("Akademska godina prijave ne postoji."));
        if (datum.isBefore(ag.getDatumOd()) || datum.isAfter(ag.getDatumDo())) {
            throw new ValidacijaException("Datum " + sta + " mora biti u periodu AG " + ag.getNaziv() + ": "
                    + DATUM.format(ag.getDatumOd()) + " – " + DATUM.format(ag.getDatumDo()) + ".");
        }
    }

    /** Razduženje i premještaj se unose na dan kad su se desili, nikad unaprijed (bug 19). */
    private void provjeriNijeUBuducnosti(LocalDate datum, String sta) {
        LocalDate danas = LocalDate.now(sat);
        if (datum.isAfter(danas)) {
            throw new ValidacijaException("Datum " + sta + " ne može biti poslije današnjeg dana ("
                    + DATUM.format(danas) + ").");
        }
    }

    private static void provjeriNijePrijeZaduzenja(LocalDate datum, Smjestaj s, String sta) {
        if (datum == null) {
            throw new ValidacijaException("Datum " + sta + " je obavezan.");
        }
        if (datum.isBefore(s.getDatumZaduzenja())) {
            throw new ValidacijaException("Datum " + sta + " ne može biti prije zaduženja ("
                    + DATUM.format(s.getDatumZaduzenja()) + ").");
        }
    }

    private Smjestaj aktivni(Long prijavaId) {
        return smjestajDao.findAktivni(prijavaId)
                .orElseThrow(() -> new PoslovnoPraviloException("Student nema aktivan smještaj."));
    }

    private String brojSobe(Long sobaId) {
        return sobaDao.findById(sobaId).map(Soba::getBroj).orElse("?");
    }

    private static String napomena(String napomena) {
        String n = prazanUNull(napomena);
        if (n != null && n.length() > MAX_NAPOMENA) {
            throw new ValidacijaException("Napomena može imati najviše " + MAX_NAPOMENA + " znakova.");
        }
        return n;
    }

    private static String prazanUNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
