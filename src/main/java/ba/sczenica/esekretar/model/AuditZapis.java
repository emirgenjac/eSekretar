package ba.sczenica.esekretar.model;

import java.time.LocalDateTime;

/**
 * Jedan red historije promjena (tabela {@code audit_log}, Z-03). Samo za čitanje.
 *
 * @param korisnik prikazno ime korisnika ili null ako je promjenu napravio sistem
 */
public record AuditZapis(
        Long id,
        LocalDateTime vrijeme,
        Long korisnikId,
        String korisnik,
        AkcijaAudita akcija,
        PodrucjeAudita podrucje,
        Long entitetId,
        String opis) {
}
