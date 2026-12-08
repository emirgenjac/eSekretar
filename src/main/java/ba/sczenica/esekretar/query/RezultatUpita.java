package ba.sczenica.esekretar.query;

import java.util.List;

/** Rezultat pokrenutog custom upita: kolone redom i redovi sa sirovim vrijednostima iz baze. */
public record RezultatUpita(List<KolonaUpita> kolone, List<List<Object>> redovi) {

    public RezultatUpita {
        kolone = List.copyOf(kolone);
        redovi = List.copyOf(redovi);
    }
}
