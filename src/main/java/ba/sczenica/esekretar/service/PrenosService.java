package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.dao.PrenosDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.KandidatZaPrenos;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.RezultatPrenosa;
import ba.sczenica.esekretar.util.TransactionManager;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Prenos studenata u novu akademsku godinu (M-04, FR-13, SRS 4.5, mockupi D05-07 i D05-08).
 *
 * <p>Za svakog odabranog studenta pravi novu prijavu u ciljnoj AG sa statusom PRIJAVLJEN i vezom na staru
 * prijavu ({@code prethodna_prijava_id}). Prenosi se fakultet, godina studija, trajanje, godina upisa i broj
 * kartice. Ne prenosi se broj ugovora, uvjerenja, bodovi, soba ni uplate: smještaj i uplate nove godine
 * kreću od nule. Stara prijava ostaje kakva jeste.
 *
 * <p>Cijeli prenos je jedna transakcija (NFR-05): ako jedna prijava ne uspije, ne upisuje se nijedna.
 */
public class PrenosService {

    private static final Logger log = LoggerFactory.getLogger(PrenosService.class);

    /**
     * @param sljedecaGodinaStudija godina studija +1 (II -> III); završna godina i nerimski unos ostaju isti
     * @param prethodnaSobaUNapomenu broj sobe iz izvorne AG ide u napomenu nove prijave, da se lakše zaduži
     *                               ista soba (soba se sama ne prenosi, vidi SRS 4.5)
     */
    public record Opcije(boolean sljedecaGodinaStudija, boolean prethodnaSobaUNapomenu) {
        public static final Opcije PODRAZUMIJEVANO = new Opcije(true, true);
    }

    private final PrenosDao prenosDao;
    private final AkademskaGodinaDao godinaDao;
    private final PrijavaService prijavaService;
    private final UplataService uplataService;
    private final TransactionManager tx;

    /** @param uplataService za upozorenje o dugu; može biti null (tada se dug ne prikazuje) */
    public PrenosService(PrenosDao prenosDao, AkademskaGodinaDao godinaDao, PrijavaService prijavaService,
                         UplataService uplataService, TransactionManager tx) {
        this.prenosDao = Objects.requireNonNull(prenosDao);
        this.godinaDao = Objects.requireNonNull(godinaDao);
        this.prijavaService = Objects.requireNonNull(prijavaService);
        this.uplataService = uplataService;
        this.tx = Objects.requireNonNull(tx);
    }

    /** Sve AG, novije prve (izbor "Iz AG"). */
    public List<AkademskaGodina> getGodine() {
        return godinaDao.findAll().stream()
                .sorted(Comparator.comparing(AkademskaGodina::getDatumOd).reversed())
                .toList();
    }

    /** AG koje počinju poslije izvorne, najbliža prva (izbor "U AG"). */
    public List<AkademskaGodina> getCiljneGodine(Long izGodinaId) {
        AkademskaGodina iz = godina(izGodinaId);
        return godinaDao.findAll().stream()
                .filter(g -> g.getDatumOd().isAfter(iz.getDatumOd()))
                .sorted(Comparator.comparing(AkademskaGodina::getDatumOd))
                .toList();
    }

    /** Sve prijave izvorne AG, s dugom iz te AG. Filtriranje po statusu i fakultetu radi ekran. */
    public List<KandidatZaPrenos> getKandidati(Long izGodinaId, Long uGodinaId) {
        provjeriGodine(godina(izGodinaId), godina(uGodinaId));
        Map<Long, BigDecimal> dugovi = dugovi(izGodinaId);
        return prenosDao.findKandidati(izGodinaId, uGodinaId).stream()
                .map(k -> k.saDugom(dugovi.get(k.prijavaId())))
                .toList();
    }

    /**
     * Upisuje nove prijave u ciljnu AG, sve ili nijednu.
     *
     * @param prijave id-jevi prijava iz izvorne AG koje je sekretarica odabrala
     * @return nove prijave i broj preskočenih (student je u međuvremenu dobio prijavu u ciljnoj AG)
     * @throws PoslovnoPraviloException ništa nije odabrano, godine nisu dobre ili prijava nije iz izvorne AG
     */
    public RezultatPrenosa prenesi(Long izGodinaId, Long uGodinaId, Collection<Long> prijave, Opcije opcije) {
        Objects.requireNonNull(opcije, "opcije");
        if (prijave == null || prijave.isEmpty()) {
            throw new PoslovnoPraviloException("Nije odabran nijedan student za prenos.");
        }
        AkademskaGodina iz = godina(izGodinaId);
        AkademskaGodina u = godina(uGodinaId);
        provjeriGodine(iz, u);
        return tx.inTransaction(() -> {
            Map<Long, KandidatZaPrenos> kandidati = prenosDao.findKandidati(izGodinaId, uGodinaId).stream()
                    .collect(Collectors.toMap(KandidatZaPrenos::prijavaId, Function.identity()));
            List<Long> nove = new ArrayList<>();
            int preskoceno = 0;
            for (Long prijavaId : prijave.stream().distinct().toList()) {
                KandidatZaPrenos k = kandidati.get(prijavaId);
                if (k == null) {
                    throw new PoslovnoPraviloException("Prijava " + prijavaId + " nije iz AG " + iz.getNaziv() + ".");
                }
                if (!k.mozeSePrenijeti()) {
                    preskoceno++;
                    continue;
                }
                nove.add(prijavaService.kreirajPrenosom(novaPrijava(k, iz, u, opcije), "Prenos iz " + iz.getNaziv()));
            }
            log.info("Prenos {} -> {}: {} novih prijava, {} preskočeno", iz.getNaziv(), u.getNaziv(), nove.size(),
                    preskoceno);
            return new RezultatPrenosa(List.copyOf(nove), preskoceno);
        });
    }

    static Prijava novaPrijava(KandidatZaPrenos k, AkademskaGodina iz, AkademskaGodina u, Opcije opcije) {
        Prijava p = new Prijava();
        p.setStudentId(k.studentId());
        p.setAkademskaGodinaId(u.getId());
        p.setPrethodnaPrijavaId(k.prijavaId());
        p.setFakultet(k.fakultet());
        p.setGodinaStudijaCiklus(opcije.sljedecaGodinaStudija() ? k.sljedecaGodinaStudija() : k.godinaStudijaCiklus());
        p.setTrajanjeStudija(k.trajanjeStudija());
        p.setGodinaUpisa(k.godinaUpisa());
        p.setBrojKartice(k.brojKartice());
        String napomena = "Preneseno iz " + iz.getNaziv();
        if (opcije.prethodnaSobaUNapomenu() && k.zadnjaSoba() != null) {
            napomena += ", soba " + k.zadnjaSoba();
        }
        p.setNapomena(napomena + ".");
        return p;
    }

    private Map<Long, BigDecimal> dugovi(Long godinaId) {
        if (uplataService == null) {
            return Map.of();
        }
        try {
            return uplataService.getMatrica(godinaId).stream()
                    .filter(k -> k.dug() != null)
                    .collect(Collectors.toMap(KarticaUplata::prijavaId, KarticaUplata::dug, (a, b) -> a));
        } catch (PoslovnoPraviloException e) {
            // npr. AG bez cijene: prenos ide i bez upozorenja o dugu
            log.warn("Dug za prenos nije izračunat: {}", e.getMessage());
            return Map.of();
        }
    }

    private static void provjeriGodine(AkademskaGodina iz, AkademskaGodina u) {
        if (!u.getDatumOd().isAfter(iz.getDatumOd())) {
            throw new PoslovnoPraviloException("Prenos ide samo u kasniju akademsku godinu ("
                    + u.getNaziv() + " nije poslije " + iz.getNaziv() + ").");
        }
    }

    private AkademskaGodina godina(Long id) {
        Objects.requireNonNull(id, "akademska godina");
        return godinaDao.findById(id)
                .orElseThrow(() -> new PoslovnoPraviloException("Akademska godina ne postoji."));
    }
}
