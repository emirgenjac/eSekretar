package ba.sczenica.esekretar.report;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Sadržaj jednog izvještaja, nezavisno od formata: zaglavlje ustanove, naslov, kolone, redovi i kraj spiska.
 * Isti objekat ide na ekran, u PDF ({@link PdfExporter}) i u .xlsx ({@link ExcelExporter}), pa su redovi
 * i redoslijed svuda isti (D-07 §1). Pravi se preko {@link #builder(String)}.
 *
 * <p>Ćelija je {@code String}, {@code Number}, {@code LocalDate} ili {@code null} (prazno).
 */
public final class TableData {

    /** Jedan red tabele; istaknut red (npr. "Ukupno" ili naslov grupe) je podebljan. */
    public record Red(List<Object> celije, boolean istaknut) {
        public Red {
            celije = Collections.unmodifiableList(new ArrayList<>(celije));
        }

        public Object celija(int i) {
            return i < celije.size() ? celije.get(i) : null;
        }
    }

    private final String naslov;
    private final String podnaslov;
    private final String naslovDokumenta;
    private final String podnozje;
    private final String nazivSheeta;
    private final String nazivFajla;
    private final String ustanova;
    private final String adresaUstanove;
    private final LocalDate datum;
    private final boolean sluzbeni;
    private final boolean polozeno;
    private final boolean dijeliKolone;
    private final String ukupno;
    private final List<Kolona> kolone;
    private final List<Red> redovi;

    private TableData(Builder b) {
        this.naslov = b.naslov;
        this.podnaslov = b.podnaslov;
        this.naslovDokumenta = b.naslovDokumenta == null ? b.naslov : b.naslovDokumenta;
        this.podnozje = b.podnozje == null ? "eSekretar" : b.podnozje;
        this.nazivSheeta = sheet(b.nazivSheeta == null ? "Izvještaj" : b.nazivSheeta);
        this.nazivFajla = b.nazivFajla == null ? "Izvjestaj" : b.nazivFajla;
        this.ustanova = b.ustanova;
        this.adresaUstanove = b.adresaUstanove;
        this.datum = Objects.requireNonNull(b.datum, "datum");
        this.sluzbeni = b.sluzbeni;
        this.polozeno = b.polozeno;
        this.dijeliKolone = b.dijeliKolone;
        this.ukupno = b.ukupno;
        this.kolone = List.copyOf(b.kolone);
        this.redovi = List.copyOf(b.redovi);
        if (kolone.size() < 2) {
            throw new IllegalArgumentException("Izvještaj mora imati bar dvije kolone");
        }
    }

    public static Builder builder(String naslov) {
        return new Builder(naslov);
    }

    /** Naziv sheeta: najviše 31 znak, bez znakova koje Excel ne dozvoljava. */
    private static String sheet(String naziv) {
        String cisto = naziv.replaceAll("[\\\\/?*\\[\\]:]", " ").strip();
        return cisto.length() > 31 ? cisto.substring(0, 31) : cisto;
    }

    /** Naslov u sredini, npr. "SPISAK STUDENATA SMJEŠTENIH U STUDENTSKOM DOMU". */
    public String naslov() {
        return naslov;
    }

    /** Red ispod naslova (AG, stanje na dan); može biti null. */
    public String podnaslov() {
        return podnaslov;
    }

    /** Naslov u metapodacima PDF-a i svojstvima .xlsx fajla. */
    public String naslovDokumenta() {
        return naslovDokumenta;
    }

    /** Lijevi dio podnožja svake strane; desno ide "Strana X od Y". */
    public String podnozje() {
        return podnozje;
    }

    public String nazivSheeta() {
        return nazivSheeta;
    }

    /** Predloženi naziv fajla bez ekstenzije (D-07 §9), npr. "Ministarstvo_2026-2027_2026-11-18". */
    public String nazivFajla() {
        return nazivFajla;
    }

    public String ustanova() {
        return ustanova;
    }

    public String adresaUstanove() {
        return adresaUstanove;
    }

    /** Datum izvoza (u zaglavlju i kod potpisa). */
    public LocalDate datum() {
        return datum;
    }

    /** Službeni dokument: polje "Broj:" u zaglavlju te mjesto, datum i potpisi na kraju (D-07 §3). */
    public boolean sluzbeni() {
        return sluzbeni;
    }

    /** A4 položeno (landscape). */
    public boolean polozeno() {
        return polozeno;
    }

    /**
     * Širok custom upit: PDF dijeli kolone u dijelove koji stanu na stranicu,
     * umjesto da tabela izađe van desne ivice.
     */
    public boolean dijeliKolone() {
        return dijeliKolone;
    }

    /** Tekst ispod tabele, npr. "Ukupno studenata: 61"; može biti null. */
    public String ukupno() {
        return ukupno;
    }

    public List<Kolona> kolone() {
        return kolone;
    }

    public List<Red> redovi() {
        return redovi;
    }

    /** Mjesto za "Zenica, 18.11.2026.": dio adrese ustanove poslije posljednjeg zareza (D-07 §3). */
    public String mjesto() {
        if (adresaUstanove == null) {
            return null;
        }
        int zarez = adresaUstanove.lastIndexOf(',');
        if (zarez < 0) {
            return null;
        }
        String m = adresaUstanove.substring(zarez + 1).strip();
        return m.isEmpty() ? null : m;
    }

    /** "Zenica, 18.11.2026." ili samo datum ako mjesto nije poznato. */
    public String mjestoIDatum() {
        String d = Formatiranje.datum(datum);
        String m = mjesto();
        return m == null ? d : m + ", " + d;
    }

    public static final class Builder {
        private final String naslov;
        private String podnaslov;
        private String naslovDokumenta;
        private String podnozje;
        private String nazivSheeta;
        private String nazivFajla;
        private String ustanova;
        private String adresaUstanove;
        private LocalDate datum;
        private boolean sluzbeni;
        private boolean polozeno = true;
        private boolean dijeliKolone;
        private String ukupno;
        private final List<Kolona> kolone = new ArrayList<>();
        private final List<Red> redovi = new ArrayList<>();

        private Builder(String naslov) {
            this.naslov = Objects.requireNonNull(naslov, "naslov");
        }

        public Builder podnaslov(String v) {
            this.podnaslov = v;
            return this;
        }

        public Builder naslovDokumenta(String v) {
            this.naslovDokumenta = v;
            return this;
        }

        public Builder podnozje(String v) {
            this.podnozje = v;
            return this;
        }

        public Builder nazivSheeta(String v) {
            this.nazivSheeta = v;
            return this;
        }

        public Builder nazivFajla(String v) {
            this.nazivFajla = v;
            return this;
        }

        public Builder ustanova(String naziv, String adresa) {
            this.ustanova = naziv;
            this.adresaUstanove = adresa;
            return this;
        }

        public Builder datum(LocalDate v) {
            this.datum = v;
            return this;
        }

        public Builder sluzbeni(boolean v) {
            this.sluzbeni = v;
            return this;
        }

        public Builder polozeno(boolean v) {
            this.polozeno = v;
            return this;
        }

        public Builder dijeliKolone() {
            this.dijeliKolone = true;
            return this;
        }

        public Builder ukupno(String v) {
            this.ukupno = v;
            return this;
        }

        public Builder kolona(Kolona k) {
            kolone.add(k);
            return this;
        }

        public Builder kolone(List<Kolona> k) {
            kolone.addAll(k);
            return this;
        }

        public Builder red(Object... celije) {
            redovi.add(new Red(Arrays.asList(celije), false));
            return this;
        }

        public Builder red(List<?> celije) {
            redovi.add(new Red(new ArrayList<>(celije), false));
            return this;
        }

        public Builder istaknutRed(Object... celije) {
            redovi.add(new Red(Arrays.asList(celije), true));
            return this;
        }

        public Builder istaknutRed(List<?> celije) {
            redovi.add(new Red(new ArrayList<>(celije), true));
            return this;
        }

        public TableData build() {
            return new TableData(this);
        }
    }
}
