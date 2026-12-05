package ba.sczenica.esekretar.model;

import java.time.LocalDate;

/**
 * Filter ekrana "Historija promjena". Svako polje može biti null (= bez tog uslova).
 *
 * @param od      od datuma, uključivo
 * @param doDatum do datuma, uključivo (cijeli dan)
 * @param tekst   dio opisa, npr. prezime studenta ili broj sobe
 */
public record AuditFilter(
        LocalDate od,
        LocalDate doDatum,
        PodrucjeAudita podrucje,
        Long korisnikId,
        String tekst) {

    public static AuditFilter svi() {
        return new AuditFilter(null, null, null, null, null);
    }
}
