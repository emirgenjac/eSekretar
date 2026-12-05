package ba.sczenica.esekretar.model;

import java.util.List;

/**
 * Tri taba ekrana D05-04 za jednu AG.
 *
 * @param naListi            po rangu (bodovi opadajuće, pa datum prijave rastuće)
 * @param primljeniNaknadno  primljeni sa liste (i ako su poslije iseljeni)
 * @param odbijeni           sve odbijene prijave AG, i one odbijene prije liste
 */
public record ListaCekanja(List<RedListeCekanja> naListi, List<RedListeCekanja> primljeniNaknadno,
                           List<RedListeCekanja> odbijeni) {

    public ListaCekanja {
        naListi = List.copyOf(naListi);
        primljeniNaknadno = List.copyOf(primljeniNaknadno);
        odbijeni = List.copyOf(odbijeni);
    }

    public long naListi(Spol spol) {
        return naListi.stream().filter(r -> r.spol() == spol).count();
    }
}
