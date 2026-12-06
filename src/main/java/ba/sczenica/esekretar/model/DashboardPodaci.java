package ba.sczenica.esekretar.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Sve što prikazuje dashboard (M-05, FR-17, mockup D05-09) za aktivnu AG, na dan {@code stanjeNa}.
 *
 * @param naListi                 prijave na listi čekanja po rangu (prva = rang 1)
 * @param prijavePoStatusu        broj prijava AG po statusu, svi statusi (i oni s 0)
 * @param strani                  strani studenti s prijavom koja nije odbijena ni iseljena
 * @param straniBoravakIstice     od njih, kome boravak ističe u narednih 30 dana ili je već istekao
 * @param cijenaUnesena           false kad AG nema cijenu; tada su uplate prazne, a dug 0
 * @param dospjeliDug             zbir pozitivnog {@code dug_dospjeli} (samo završeni mjeseci)
 * @param posljednjiZavrseniMjesec posljednji završeni mjesec AG, ili null ako nijedan nije završen
 */
public record DashboardPodaci(
        Long godinaId,
        String nazivGodine,
        LocalDate stanjeNa,
        SobeSazetak sobe,
        List<PopunjenostSprata> spratovi,
        Map<StatusPrijave, Integer> prijavePoStatusu,
        List<RedListeCekanja> naListi,
        int strani,
        int straniBoravakIstice,
        boolean cijenaUnesena,
        List<UplateMjeseca> uplate,
        BigDecimal dospjeliDug,
        int duzniciDospjelo,
        YearMonth posljednjiZavrseniMjesec) {

    public DashboardPodaci {
        spratovi = List.copyOf(spratovi);
        EnumMap<StatusPrijave, Integer> poStatusu = new EnumMap<>(StatusPrijave.class);
        for (StatusPrijave s : StatusPrijave.values()) {
            poStatusu.put(s, prijavePoStatusu.getOrDefault(s, 0));
        }
        prijavePoStatusu = Collections.unmodifiableMap(poStatusu);
        naListi = List.copyOf(naListi);
        uplate = List.copyOf(uplate);
    }

    public int brojPrijava() {
        return prijavePoStatusu.values().stream().mapToInt(Integer::intValue).sum();
    }

    public int brojNaListi() {
        return naListi.size();
    }

    public long naListi(Spol spol) {
        return naListi.stream().filter(r -> r.spol() == spol).count();
    }

    /** Prvih {@code n} s liste čekanja (kartica na dashboardu ima 5). */
    public List<RedListeCekanja> prviNaListi(int n) {
        return naListi.subList(0, Math.min(n, naListi.size()));
    }

    /**
     * Dug kroz godinu: za svaki mjesec koji je počeo, obaveza minus uplaćeno za sve mjesece do njega,
     * uključujući i taj. Posljednja tačka je dug do danas. Mjeseci koji nisu počeli se ne crtaju.
     */
    public List<BigDecimal> kumulativniDug() {
        List<BigDecimal> tacke = new ArrayList<>();
        BigDecimal dug = BigDecimal.ZERO;
        for (UplateMjeseca m : uplate) {
            if (!m.poceo()) {
                break;
            }
            dug = dug.add(m.obaveza()).subtract(m.uplaceno());
            tacke.add(dug);
        }
        return tacke;
    }
}
