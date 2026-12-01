package ba.sczenica.esekretar.model;

import java.math.BigDecimal;

/**
 * Red tabele na ekranu "Akademske godine i cijena" (D06-08).
 *
 * @param cijena      null ako cijena još nije unesena
 * @param brojPrijava broj prijava u toj AG
 */
public record AkademskaGodinaPregled(
        AkademskaGodina godina,
        CijenaSmjestaja cijena,
        StatusAkademskeGodine status,
        int brojPrijava) {

    public BigDecimal iznos() {
        return cijena == null ? null : cijena.getIznos();
    }

    /** Cijena se smije unijeti ako je još nema ili ako je AG u pripremi (FR-04). */
    public boolean cijenaIzmjenjiva() {
        return cijena == null || status == StatusAkademskeGodine.U_PRIPREMI;
    }
}
