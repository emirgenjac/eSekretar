package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.dao.CijenaSmjestajaDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.CijenaSmjestaja;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import ba.sczenica.esekretar.model.StatusAkademskeGodine;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Cijena smještaja po akademskoj godini (FR-04, UC-06).
 * Jedna cijena po AG; vrijedi od početka te AG. Cijena aktivne ili zatvorene AG se ne mijenja,
 * pa stari obračuni ostaju po staroj cijeni (npr. 150 -> 165).
 */
public class CijenaService {

    /** Početna cijena iz SRS-a, prijedlog kad još nema nijedne cijene. */
    public static final BigDecimal POCETNA_CIJENA = new BigDecimal("165.00");

    static final BigDecimal MAKS_IZNOS = new BigDecimal("999999.99");
    static final int MAKS_BROJ_ODLUKE = 50;

    private final CijenaSmjestajaDao cijenaDao;
    private final AkademskaGodinaDao godinaDao;
    private final Supplier<Long> trenutniKorisnikId;
    private final Clock clock;
    private final Audit audit;

    /**
     * @param trenutniKorisnikId id prijavljenog korisnika (iz Session), upisuje se u korisnik_id
     */
    public CijenaService(CijenaSmjestajaDao cijenaDao, AkademskaGodinaDao godinaDao,
                         Supplier<Long> trenutniKorisnikId, Clock clock, Audit audit) {
        this.cijenaDao = cijenaDao;
        this.godinaDao = godinaDao;
        this.trenutniKorisnikId = trenutniKorisnikId;
        this.clock = clock;
        this.audit = Objects.requireNonNull(audit);
    }

    public CijenaService(CijenaSmjestajaDao cijenaDao, AkademskaGodinaDao godinaDao,
                         Supplier<Long> trenutniKorisnikId, Clock clock) {
        this(cijenaDao, godinaDao, trenutniKorisnikId, clock, Audit.NISTA);
    }

    public CijenaService(CijenaSmjestajaDao cijenaDao, AkademskaGodinaDao godinaDao,
                         Supplier<Long> trenutniKorisnikId) {
        this(cijenaDao, godinaDao, trenutniKorisnikId, Clock.systemDefaultZone());
    }

    public void postaviCijenu(Long godinaId, BigDecimal iznos, LocalDate datumOdluke) {
        postaviCijenu(godinaId, iznos, datumOdluke, null);
    }

    /**
     * Unosi ili mijenja cijenu za AG.
     *
     * @param brojOdluke broj odluke UO, npr. 01-02-115/27 (opciono)
     * @throws ValidacijaException      pogrešan iznos, datum ili broj odluke
     * @throws PoslovnoPraviloException AG ne postoji ili joj se cijena više ne smije mijenjati
     */
    public void postaviCijenu(Long godinaId, BigDecimal iznos, LocalDate datumOdluke, String brojOdluke) {
        Map<String, String> greske = validiraj(iznos, datumOdluke, brojOdluke);
        if (!greske.isEmpty()) {
            throw new ValidacijaException(greske);
        }
        AkademskaGodina godina = godinaDao.findById(godinaId)
                .orElseThrow(() -> new PoslovnoPraviloException("Akademska godina ne postoji."));
        CijenaSmjestaja cijena = cijenaDao.findByGodina(godinaId).orElse(null);
        BigDecimal stariIznos = cijena == null ? null : cijena.getIznos();
        if (cijena != null) {
            StatusAkademskeGodine status = StatusAkademskeGodine.odredi(
                    godina, godinaDao.findAktivna().orElse(null), LocalDate.now(clock));
            if (status != StatusAkademskeGodine.U_PRIPREMI) {
                throw new PoslovnoPraviloException("Cijena za AG " + godina.getNaziv()
                        + " je već unesena i ne može se mijenjati jer je godina " + status.getOpis()
                        + ". Obračuni te godine ostaju po postojećoj cijeni.");
            }
        } else {
            cijena = new CijenaSmjestaja();
            cijena.setAkademskaGodinaId(godinaId);
        }
        cijena.setIznos(iznos.setScale(2, RoundingMode.UNNECESSARY));
        cijena.setDatumOdluke(datumOdluke);
        cijena.setBrojOdluke(prazanUNull(brojOdluke));
        cijena.setKorisnikId(trenutniKorisnikId.get());
        cijenaDao.save(cijena);
        String opis = stariIznos == null
                ? "Unesena cijena za AG " + godina.getNaziv() + ": " + Izmjene.prikaz(cijena.getIznos()) + " KM"
                : "Izmijenjena cijena za AG " + godina.getNaziv() + ": " + Izmjene.prikaz(stariIznos) + " → "
                        + Izmjene.prikaz(cijena.getIznos()) + " KM";
        if (cijena.getBrojOdluke() != null) {
            opis += ", odluka " + cijena.getBrojOdluke();
        }
        audit.zabiljezi(stariIznos == null ? AkcijaAudita.DODAVANJE : AkcijaAudita.IZMJENA,
                PodrucjeAudita.CIJENA, godinaId, opis);
    }

    /** Provjera unosa bez pristupa bazi; ključevi su imena polja (iznos, datumOdluke, brojOdluke). */
    public Map<String, String> validiraj(BigDecimal iznos, LocalDate datumOdluke, String brojOdluke) {
        Map<String, String> greske = new LinkedHashMap<>();
        if (iznos == null) {
            greske.put("iznos", "Unesite cijenu.");
        } else if (iznos.signum() <= 0) {
            greske.put("iznos", "Cijena mora biti veća od nule.");
        } else if (iznos.stripTrailingZeros().scale() > 2) {
            greske.put("iznos", "Cijena može imati najviše dvije decimale.");
        } else if (iznos.compareTo(MAKS_IZNOS) > 0) {
            greske.put("iznos", "Cijena je prevelika.");
        }
        if (datumOdluke != null && datumOdluke.isAfter(LocalDate.now(clock))) {
            greske.put("datumOdluke", "Datum odluke ne može biti u budućnosti.");
        }
        if (brojOdluke != null && brojOdluke.strip().length() > MAKS_BROJ_ODLUKE) {
            greske.put("brojOdluke", "Broj odluke može imati najviše " + MAKS_BROJ_ODLUKE + " znakova.");
        }
        return greske;
    }

    /** Mjesečna cijena za AG; koristi je obračun uplata (N-04). */
    public BigDecimal getCijena(Long godinaId) {
        return cijenaDao.findByGodina(godinaId)
                .map(CijenaSmjestaja::getIznos)
                .orElseThrow(() -> new PoslovnoPraviloException(
                        "Za ovu akademsku godinu nije unesena cijena smještaja."));
    }

    /** Sve cijene po AG, najnovija prva. */
    public List<CijenaSmjestaja> getHistorija() {
        return cijenaDao.findHistorija();
    }

    /** Prijedlog za novu AG: cijena najnovije AG koja je ima, inače 165,00 KM. */
    public BigDecimal getPredlozenaCijena() {
        List<CijenaSmjestaja> historija = cijenaDao.findHistorija();
        return historija.isEmpty() ? POCETNA_CIJENA : historija.getFirst().getIznos();
    }

    private static String prazanUNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
