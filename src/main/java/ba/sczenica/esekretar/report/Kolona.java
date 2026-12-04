package ba.sczenica.esekretar.report;

import java.util.Objects;

/**
 * Kolona izvještaja.
 *
 * @param naslov     naslov u zaglavlju tabele, tačno kako se ispisuje
 * @param tip        tip vrijednosti (format ćelije)
 * @param sirina     širina u Excel znakovima; u PDF-u se koristi kao relativna širina
 * @param poravnanje poravnanje vrijednosti
 * @param prelom     smije li se vrijednost prelomiti u više redova (npr. fakultet)
 */
public record Kolona(String naslov, TipKolone tip, double sirina, Poravnanje poravnanje, boolean prelom) {

    public Kolona {
        Objects.requireNonNull(naslov, "naslov");
        Objects.requireNonNull(tip, "tip");
        Objects.requireNonNull(poravnanje, "poravnanje");
        if (sirina <= 0) {
            throw new IllegalArgumentException("Širina kolone mora biti veća od nule: " + naslov);
        }
    }

    public static Kolona tekst(String naslov, double sirina) {
        return of(naslov, TipKolone.TEKST, sirina);
    }

    public static Kolona sifra(String naslov, double sirina) {
        return of(naslov, TipKolone.SIFRA, sirina);
    }

    public static Kolona broj(String naslov, double sirina) {
        return of(naslov, TipKolone.BROJ, sirina);
    }

    public static Kolona iznos(String naslov, double sirina) {
        return of(naslov, TipKolone.IZNOS, sirina);
    }

    public static Kolona datum(String naslov, double sirina) {
        return of(naslov, TipKolone.DATUM, sirina);
    }

    private static Kolona of(String naslov, TipKolone tip, double sirina) {
        return new Kolona(naslov, tip, sirina, tip.podrazumijevanoPoravnanje(), false);
    }

    public Kolona centar() {
        return new Kolona(naslov, tip, sirina, Poravnanje.CENTAR, prelom);
    }

    public Kolona sPrelomom() {
        return new Kolona(naslov, tip, sirina, poravnanje, true);
    }
}
