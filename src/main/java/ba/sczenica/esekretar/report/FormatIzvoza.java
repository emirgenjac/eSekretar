package ba.sczenica.esekretar.report;

/** Format u koji se izvozi izvještaj (FR-15: svaki izvještaj nudi oba). */
public enum FormatIzvoza {
    PDF("pdf", "PDF"),
    XLSX("xlsx", "Excel (.xlsx)");

    private final String ekstenzija;
    private final String naziv;

    FormatIzvoza(String ekstenzija, String naziv) {
        this.ekstenzija = ekstenzija;
        this.naziv = naziv;
    }

    public String ekstenzija() {
        return ekstenzija;
    }

    public String naziv() {
        return naziv;
    }

    /** Dodaje ekstenziju ako je korisnik obriše (D-07 §9). */
    public String saEkstenzijom(String nazivFajla) {
        return nazivFajla.toLowerCase(java.util.Locale.ROOT).endsWith("." + ekstenzija)
                ? nazivFajla : nazivFajla + "." + ekstenzija;
    }
}
