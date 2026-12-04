package ba.sczenica.esekretar.report;

/**
 * Tip vrijednosti u koloni izvještaja. Određuje format ćelije u Excelu i poravnanje.
 * <ul>
 *   <li>TEKST - običan tekst (ime, fakultet), lijevo;</li>
 *   <li>SIFRA - tekst koji izgleda kao broj (JMBG, broj ugovora, godina studija, soba): u Excelu format
 *       {@code @}, da se ne izgubi vodeća nula (D-07 §8);</li>
 *   <li>BROJ - cijeli broj (R.br., trajanje, godina upisa); BigDecimal u ovoj koloni ide s dvije decimale;</li>
 *   <li>IZNOS - iznos s dvije decimale (KM, bodovi);</li>
 *   <li>DATUM - LocalDate, prikaz dd.MM.yyyy.</li>
 * </ul>
 */
public enum TipKolone {
    TEKST(Poravnanje.LIJEVO),
    SIFRA(Poravnanje.LIJEVO),
    BROJ(Poravnanje.CENTAR),
    IZNOS(Poravnanje.DESNO),
    DATUM(Poravnanje.CENTAR);

    private final Poravnanje poravnanje;

    TipKolone(Poravnanje poravnanje) {
        this.poravnanje = poravnanje;
    }

    public Poravnanje podrazumijevanoPoravnanje() {
        return poravnanje;
    }
}
