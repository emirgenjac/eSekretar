package ba.sczenica.esekretar.service;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Omotač oko {@link NotifikacijaObjava} za NOT pravila koja se provjeravaju često (poslije svake uplate,
 * svakih sat vremena). Ista poruka za isti ključ se ne objavljuje ponovo, pa nema novog toasta i ne vraća
 * se obavijest koju je sekretarica već pročitala ili obrisala. Nova poruka (npr. promijenio se spisak) se
 * objavi. Isto radi i {@code NotifikacijaPravilaStudenata} (BUGOVI.md 25 i 26).
 */
public final class ObjavaBezPonavljanja implements NotifikacijaObjava {

    private final NotifikacijaObjava objava;
    /** Posljednja objavljena poruka po ključu; vrijednost null znači da je obavijest uklonjena. */
    private final Map<String, String> objavljeno = new HashMap<>();

    public ObjavaBezPonavljanja(NotifikacijaObjava objava) {
        this.objava = Objects.requireNonNull(objava, "objava");
    }

    @Override
    public synchronized void objavi(String kljuc, String naslov, String poruka) {
        String tekst = naslov + "\n" + poruka;
        if (objavljeno.containsKey(kljuc) && tekst.equals(objavljeno.get(kljuc))) {
            return;
        }
        objava.objavi(kljuc, naslov, poruka);
        objavljeno.put(kljuc, tekst);
    }

    @Override
    public synchronized void ukloni(String kljuc) {
        if (objavljeno.containsKey(kljuc) && objavljeno.get(kljuc) == null) {
            return;
        }
        objava.ukloni(kljuc);
        objavljeno.put(kljuc, null);
    }

    /**
     * Zaboravi šta je objavljeno, pa sljedeća provjera opet upiše stanje u bazu. Poziva se poslije vraćanja
     * backupa, jer su obavijesti u bazi tada one iz backupa.
     */
    public synchronized void zaboravi() {
        objavljeno.clear();
    }
}
