package ba.sczenica.esekretar.query;

import java.util.List;

/** Izabrane kolone i filteri. Ovo se snima u {@code upit_sablon.definicija} kao JSON. */
public record DefinicijaUpita(List<KolonaUpita> kolone, List<FilterUpita> filteri) {

    public DefinicijaUpita {
        kolone = List.copyOf(kolone);
        filteri = List.copyOf(filteri);
    }
}
