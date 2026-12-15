package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Boravak;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.MjesecUplate;
import ba.sczenica.esekretar.model.StanjeMjeseca;
import ba.sczenica.esekretar.model.Uplata;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Obračun duga po prijavi (FR-12, ER-model §5), isto pravilo kao pogled {@code v_obracun_prijave}:
 * <ul>
 *   <li>mjesec ulazi u obavezu ako je student bio u domu bar jedan dan tog mjeseca, unutar perioda AG;
 *       premještaj u toku mjeseca ne duplira mjesec;</li>
 *   <li>obaveza po mjesecu = cijena AG (bez rata i bez dijela mjeseca); mjesec je plaćen tek kad uplata
 *       za njega pokrije cijenu (manja uplata, npr. stari podatak, ostaje neplaćena);</li>
 *   <li>u dug ulaze mjeseci koji su počeli najkasnije na dan {@code stanjeNa} (uključujući tekući);</li>
 *   <li>dug = obaveza − sve uplate prijave; "dospjeli" dug računa samo završene mjesece.</li>
 * </ul>
 * Uplata za mjesec u kojem student nije bio u domu (razdužen prije tog mjeseca) ostaje u uplaćenom, a mjesec je
 * {@code ZA_POVRAT}: preplata koju treba vratiti (bug 10).
 * Za razliku od pogleda, dan obračuna se zadaje, pa se dug može vidjeti "na dan" (D06-07) i testirati.
 */
public final class ObracunUplata {

    private ObracunUplata() {
    }

    /** Mjeseci obračuna AG, redom (X..VII); avgust i septembar se ne obračunavaju. */
    public static List<YearMonth> mjeseci(AkademskaGodina ag) {
        List<YearMonth> lista = new ArrayList<>();
        YearMonth kraj = YearMonth.from(ag.getDatumDo());
        for (YearMonth m = YearMonth.from(ag.getDatumOd()); !m.isAfter(kraj); m = m.plusMonths(1)) {
            if (m.getMonthValue() != 8 && m.getMonthValue() != 9) {
                lista.add(m);
            }
        }
        return lista;
    }

    /** Da li je student bio u domu bar jedan dan u mjesecu (unutar perioda AG). */
    public static boolean boravio(YearMonth mjesec, List<Boravak> boravci, AkademskaGodina ag) {
        LocalDate pocetak = mjesec.atDay(1);
        LocalDate kraj = mjesec.atEndOfMonth();
        for (Boravak b : boravci) {
            LocalDate od = b.datumZaduzenja().isAfter(ag.getDatumOd()) ? b.datumZaduzenja() : ag.getDatumOd();
            LocalDate doDana = b.datumRazduzenja() == null || b.datumRazduzenja().isAfter(ag.getDatumDo())
                    ? ag.getDatumDo() : b.datumRazduzenja();
            if (!pocetak.isAfter(doDana) && !kraj.isBefore(od)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Kartica jedne prijave.
     *
     * @param boravci svi smještaji prijave (bar jedan)
     */
    public static KarticaUplata obracunaj(AkademskaGodina ag, BigDecimal cijena, List<Boravak> boravci,
                                         List<Uplata> uplate, LocalDate stanjeNa) {
        if (boravci.isEmpty()) {
            throw new IllegalArgumentException("Prijava nema smještaj.");
        }
        List<Boravak> poDatumu = boravci.stream().sorted(Comparator.comparing(Boravak::datumZaduzenja)).toList();
        Boravak prvi = poDatumu.getFirst();
        Boravak posljednji = poDatumu.stream().filter(Boravak::isAktivan).findFirst().orElse(poDatumu.getLast());
        boolean aktivan = posljednji.isAktivan();
        LocalDate razduzen = aktivan ? null : posljednji.datumRazduzenja();
        Map<Integer, Uplata> poMjesecu = uplate.stream()
                .collect(Collectors.toMap(Uplata::getMjesec, Function.identity(), (a, b) -> a));

        List<MjesecUplate> mjeseci = new ArrayList<>();
        BigDecimal obaveza = BigDecimal.ZERO;
        BigDecimal obavezaDospjela = BigDecimal.ZERO;
        for (YearMonth m : mjeseci(ag)) {
            boolean boravio = boravio(m, poDatumu, ag);
            boolean poceo = !m.atDay(1).isAfter(stanjeNa);
            Uplata uplata = poMjesecu.get(m.getMonthValue());
            StanjeMjeseca stanje;
            if (uplata != null && uplata.getIznos().compareTo(cijena) >= 0) {
                stanje = StanjeMjeseca.PLACENO;
            } else if (boravio) {
                stanje = poceo ? StanjeMjeseca.NEPLACENO : StanjeMjeseca.NIJE_DOSPJELO;
            } else if (m.atEndOfMonth().isBefore(prvi.datumZaduzenja())) {
                stanje = StanjeMjeseca.PRIJE_ZADUZENJA;
            } else {
                stanje = StanjeMjeseca.POSLIJE_RAZDUZENJA;
            }
            if (uplata != null && !boravio) {
                stanje = StanjeMjeseca.ZA_POVRAT;
            }
            BigDecimal obavezaMjeseca = boravio ? cijena : BigDecimal.ZERO;
            if (boravio && poceo) {
                obaveza = obaveza.add(cijena);
            }
            if (boravio && m.atEndOfMonth().isBefore(stanjeNa)) {
                obavezaDospjela = obavezaDospjela.add(cijena);
            }
            mjeseci.add(new MjesecUplate(m, stanje, obavezaMjeseca, uplata));
        }
        BigDecimal uplaceno = uplate.stream().map(Uplata::getIznos).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new KarticaUplata(prvi.prijavaId(), prvi.getPunoIme(), posljednji.soba(), aktivan,
                prvi.datumZaduzenja(), razduzen, cijena, List.copyOf(mjeseci), obaveza, uplaceno,
                obaveza.subtract(uplaceno), obavezaDospjela.subtract(uplaceno), stanjeNa);
    }
}
