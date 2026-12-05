package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.ListaCekanjaDao;
import ba.sczenica.esekretar.model.ListaCekanja;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.RedListeCekanja;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.SobeSazetak;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.util.TransactionManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Lista čekanja (M-03, FR-10, mockupi D05-04..06).
 *
 * <p>Rang: bodovi opadajuće, kod istih bodova ranije predata prijava. Prijava bez bodova ili bez datuma
 * ide iza onih koje ih imaju. "Primi" je isti tok kao zaduženje sobe (D06-03), samo što status prvo pređe
 * u PRIMLJEN s oznakom primljen_naknadno; oboje je jedna transakcija, pa ako zaduženje ne uspije, student
 * ostaje na listi.
 */
public class ListaCekanjaService {

    /** Redoslijed na listi; isti koristi i izvještaj "Lista čekanja". */
    public static final Comparator<RedListeCekanja> RANG = Comparator
            .comparing(RedListeCekanja::bodovi, Comparator.nullsLast(Comparator.<BigDecimal>reverseOrder()))
            .thenComparing(RedListeCekanja::datumPrijave, Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
            .thenComparing(RedListeCekanja::prijavaId);

    private final ListaCekanjaDao listaDao;
    private final PrijavaService prijavaService;
    private final SmjestajService smjestajService;
    private final SobaService sobaService;
    private final TransactionManager tx;

    public ListaCekanjaService(ListaCekanjaDao listaDao, PrijavaService prijavaService,
                              SmjestajService smjestajService, SobaService sobaService, TransactionManager tx) {
        this.listaDao = Objects.requireNonNull(listaDao);
        this.prijavaService = Objects.requireNonNull(prijavaService);
        this.smjestajService = Objects.requireNonNull(smjestajService);
        this.sobaService = Objects.requireNonNull(sobaService);
        this.tx = Objects.requireNonNull(tx);
    }

    public ListaCekanja getLista(Long godinaId) {
        Objects.requireNonNull(godinaId, "godinaId");
        List<RedListeCekanja> svi = listaDao.findByGodina(godinaId);
        List<RedListeCekanja> naListi = rangiraj(svi.stream().filter(RedListeCekanja::naListi).toList());
        List<RedListeCekanja> primljeni = svi.stream().filter(r -> !r.naListi() && r.primljenNaknadno()).toList();
        List<RedListeCekanja> odbijeni = svi.stream().filter(r -> r.status() == StatusPrijave.ODBIJEN).toList();
        return new ListaCekanja(naListi, primljeni, odbijeni);
    }

    /** Poreda po {@link #RANG} i upiše rang od 1. */
    static List<RedListeCekanja> rangiraj(List<RedListeCekanja> redovi) {
        List<RedListeCekanja> poredani = new ArrayList<>(redovi);
        poredani.sort(RANG);
        List<RedListeCekanja> rez = new ArrayList<>(poredani.size());
        for (int i = 0; i < poredani.size(); i++) {
            rez.add(poredani.get(i).saRangom(i + 1));
        }
        return rez;
    }

    /**
     * Prijem sa liste i zaduženje sobe u jednoj transakciji (D05-05). Pravila sobe, datuma i kartice su
     * ista kao kod zaduženja (SmjestajService); napomena ide uz smještaj.
     *
     * @return id novog smještaja
     */
    public Long primi(Long prijavaId, Long sobaId, LocalDate datum, String brojKartice, String napomena) {
        Objects.requireNonNull(prijavaId, "prijavaId");
        if (sobaId == null) {
            throw new ValidacijaException("Izaberite sobu.");
        }
        if (datum == null) {
            throw new ValidacijaException("Datum zaduženja je obavezan.");
        }
        return tx.inTransaction(() -> {
            String broj = sobaService.getSoba(sobaId).map(Soba::getBroj)
                    .orElseThrow(() -> new PoslovnoPraviloException("Soba više ne postoji u bazi."));
            prijavaService.primiSaListe(prijavaId, "Primljen naknadno sa liste čekanja, soba " + broj);
            return smjestajService.zaduzi(prijavaId, sobaId, datum, brojKartice, napomena);
        });
    }

    /** Odbijanje sa liste (D05-06); razlog je obavezan. */
    public void odbij(Long prijavaId, String razlog) {
        prijavaService.odbij(prijavaId, razlog);
    }

    /** Izmjena ranga: novi bodovi studenta koji je na listi. */
    public void izmijeniBodove(Long prijavaId, BigDecimal bodovi) {
        tx.inTransaction(() -> {
            StatusPrijave status = prijavaService.getPrijava(prijavaId).getStatus();
            if (status != StatusPrijave.LISTA_CEKANJA) {
                throw new PoslovnoPraviloException("Bodovi se ovdje mijenjaju samo studentu na listi čekanja "
                        + "(status: " + status.getOpis() + ").");
            }
            prijavaService.izmijeniBodove(prijavaId, bodovi);
        });
    }

    /** Aktivne sobe sa slobodnim mjestom za spol studenta (izbor u dijalogu "Primi"). */
    public List<PopunjenostSobe> getSlobodneSobe(Spol spol) {
        return sobaService.getSlobodneSobe(tipZa(Objects.requireNonNull(spol, "spol")));
    }

    /** Slobodna mjesta ukupno i po tipu sobe (sažetak iznad liste). */
    public SobeSazetak getSlobodnaMjesta() {
        return sobaService.getSazetak(sobaService.getPopunjenost());
    }

    static TipSobe tipZa(Spol spol) {
        return spol == Spol.M ? TipSobe.MUSKA : TipSobe.ZENSKA;
    }
}
