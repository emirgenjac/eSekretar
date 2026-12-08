package ba.sczenica.esekretar.query;

import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.report.Formatiranje;
import ba.sczenica.esekretar.report.Kolona;
import ba.sczenica.esekretar.report.TipKolone;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/**
 * Whitelist kolona nad {@code v_student_pregled} (ER-model §6, FR-16).
 * SQL ime je konstanta ovog enuma. Korisnički unos nikad ne postaje ime kolone.
 * {@code prijava_id}, {@code student_id} i {@code akademska_godina_id} se ne nude.
 */
public enum KolonaUpita {
    PUNO_IME("puno_ime", "Prezime (ime roditelja) ime", TipPolja.TEKST, true, 28),
    PREZIME("prezime", "Prezime", TipPolja.TEKST, true, 16),
    IME("ime", "Ime", TipPolja.TEKST, true, 14),
    IME_RODITELJA("ime_roditelja", "Ime roditelja", TipPolja.TEKST, true, 16),
    JMBG("jmbg", "JMBG", TipPolja.TEKST, true, 16, TipKolone.SIFRA),
    BROJ_LICNE("broj_licne", "Broj lične karte", TipPolja.TEKST, true, 16, TipKolone.SIFRA),
    SPOL("spol", "Spol", TipPolja.IZBOR, true, 8, "M", "Z"),
    ADRESA("adresa", "Adresa", TipPolja.TEKST, true, 24),
    OPCINA("opcina", "Općina", TipPolja.TEKST, true, 16),
    KANTON("kanton", "Kanton", TipPolja.IZBOR, true, 18),
    TELEFON("telefon", "Telefon", TipPolja.TEKST, false, 14),
    EMAIL("email", "E-mail", TipPolja.TEKST, false, 22),
    TELEFONI_RODITELJA("telefoni_roditelja", "Telefoni roditelja", TipPolja.TEKST, false, 20),
    STRANI("strani", "Strani student", TipPolja.DA_NE, true, 12),
    DRZAVA("drzava", "Država", TipPolja.TEKST, true, 14),
    BROJ_PASOSA("broj_pasosa", "Broj pasoša", TipPolja.TEKST, true, 14, TipKolone.SIFRA),
    STATUS_PRIJAVE("status_prijave", "Status prijave", TipPolja.IZBOR, true, 14,
            imena(StatusPrijave.values())),
    FAKULTET("fakultet", "Fakultet", TipPolja.TEKST, true, 24),
    GODINA_STUDIJA("godina_studija_ciklus", "Godina studija / ciklus", TipPolja.TEKST, true, 16),
    TRAJANJE_STUDIJA("trajanje_studija", "Trajanje studija", TipPolja.BROJ, true, 12),
    GODINA_UPISA("godina_upisa", "Godina upisa", TipPolja.BROJ, true, 12),
    DATUM_PRIJAVE("datum_prijave", "Datum prijave", TipPolja.DATUM, true, 14),
    BROJ_UGOVORA("broj_ugovora", "Broj ugovora", TipPolja.TEKST, true, 14, TipKolone.SIFRA),
    BROJ_KARTICE("broj_kartice", "Broj kartice", TipPolja.TEKST, true, 12, TipKolone.SIFRA),
    LJEKARSKO("ljekarsko_uvjerenje", "Ljekarsko uvjerenje", TipPolja.DA_NE, true, 14),
    FAKULTETSKO("fakultetsko_uvjerenje", "Fakultetsko uvjerenje", TipPolja.DA_NE, true, 14),
    STANJE_SMJESTAJA("stanje_smjestaja", "Stanje smještaja", TipPolja.IZBOR, true, 14,
            "AKTIVAN", "RAZDUZEN", "BEZ_SMJESTAJA"),
    SOBA("soba", "Soba", TipPolja.TEKST, true, 8, TipKolone.SIFRA),
    SPRAT("sprat", "Sprat", TipPolja.BROJ, true, 8),
    DATUM_ZADUZENJA("datum_zaduzenja", "Datum zaduženja", TipPolja.DATUM, true, 14),
    DATUM_RAZDUZENJA("datum_razduzenja", "Datum razduženja", TipPolja.DATUM, true, 14),
    UPLATA_10("uplata_10", "Oktobar", TipPolja.NOVAC, true, 12),
    UPLATA_11("uplata_11", "Novembar", TipPolja.NOVAC, true, 12),
    UPLATA_12("uplata_12", "Decembar", TipPolja.NOVAC, true, 12),
    UPLATA_01("uplata_01", "Januar", TipPolja.NOVAC, true, 12),
    UPLATA_02("uplata_02", "Februar", TipPolja.NOVAC, true, 12),
    UPLATA_03("uplata_03", "Mart", TipPolja.NOVAC, true, 12),
    UPLATA_04("uplata_04", "April", TipPolja.NOVAC, true, 12),
    UPLATA_05("uplata_05", "Maj", TipPolja.NOVAC, true, 12),
    UPLATA_06("uplata_06", "Juni", TipPolja.NOVAC, true, 12),
    UPLATA_07("uplata_07", "Juli", TipPolja.NOVAC, true, 12),
    CIJENA("cijena", "Cijena", TipPolja.NOVAC, false, 12),
    MJESECI_OBAVEZE("mjeseci_obaveze", "Mjeseci obaveze", TipPolja.BROJ, true, 12),
    OBAVEZA("obaveza", "Obaveza", TipPolja.NOVAC, true, 12),
    UPLACENO("uplaceno", "Uplaćeno", TipPolja.NOVAC, true, 12),
    DUG("dug", "Dug (do danas)", TipPolja.NOVAC, true, 12),
    DUG_DOSPJELI("dug_dospjeli", "Dug za završene mjesece", TipPolja.NOVAC, true, 14),
    NEPLACEN_PRETHODNI("neplacen_prethodni_mjesec", "Neplaćen prethodni mjesec", TipPolja.DA_NE, true, 14);

    private final String sql;
    private final String labela;
    private final TipPolja tip;
    private final boolean filter;
    private final double sirina;
    private final TipKolone tipIzvjestaja;
    private final List<String> dozvoljene;

    KolonaUpita(String sql, String labela, TipPolja tip, boolean filter, double sirina) {
        this(sql, labela, tip, filter, sirina, tipIzvjestaja(tip), List.of());
    }

    KolonaUpita(String sql, String labela, TipPolja tip, boolean filter, double sirina, TipKolone tipIzvjestaja) {
        this(sql, labela, tip, filter, sirina, tipIzvjestaja, List.of());
    }

    KolonaUpita(String sql, String labela, TipPolja tip, boolean filter, double sirina, String... dozvoljene) {
        this(sql, labela, tip, filter, sirina, TipKolone.TEKST, List.of(dozvoljene));
    }

    KolonaUpita(String sql, String labela, TipPolja tip, boolean filter, double sirina, TipKolone tipIzvjestaja,
                List<String> dozvoljene) {
        if (!sql.matches("[a-z0-9_]+")) {
            throw new IllegalStateException("SQL ime kolone nije whitelist: " + sql);
        }
        this.sql = sql;
        this.labela = labela;
        this.tip = tip;
        this.filter = filter;
        this.sirina = sirina;
        this.tipIzvjestaja = tipIzvjestaja;
        this.dozvoljene = List.copyOf(dozvoljene);
    }

    /** Ime kolone u {@code v_student_pregled}. Nije korisnički unos. */
    public String sql() {
        return sql;
    }

    public String labela() {
        return labela;
    }

    public TipPolja tip() {
        return tip;
    }

    public boolean filter() {
        return filter;
    }

    /** Dozvoljene vrijednosti za IZBOR. Prazno znači šifarnik koji puni ekran (kanton). */
    public List<String> dozvoljene() {
        return dozvoljene;
    }

    public Kolona kolonaIzvjestaja() {
        return switch (tipIzvjestaja) {
            case SIFRA -> Kolona.sifra(labela, sirina);
            case BROJ -> Kolona.broj(labela, sirina);
            case IZNOS -> Kolona.iznos(labela, sirina);
            case DATUM -> Kolona.datum(labela, sirina);
            default -> Kolona.tekst(labela, sirina);
        };
    }

    public Object izBaze(ResultSet rs) throws SQLException {
        return switch (tip) {
            case DATUM -> rs.getObject(sql, LocalDate.class);
            case BROJ -> {
                int n = rs.getInt(sql);
                yield rs.wasNull() ? null : n;
            }
            case NOVAC -> rs.getBigDecimal(sql);
            case DA_NE -> {
                boolean b = rs.getBoolean(sql);
                yield rs.wasNull() ? null : b;
            }
            default -> rs.getString(sql);
        };
    }

    /** Tekst za tabelu na ekranu. */
    public String prikaz(Object vrijednost) {
        if (vrijednost == null) {
            return "";
        }
        if (this == SPOL) {
            return "Z".equals(String.valueOf(vrijednost)) ? "Ž" : String.valueOf(vrijednost);
        }
        if (this == STATUS_PRIJAVE) {
            try {
                return StatusPrijave.valueOf(String.valueOf(vrijednost)).getOpis();
            } catch (IllegalArgumentException e) {
                return String.valueOf(vrijednost);
            }
        }
        if (this == STANJE_SMJESTAJA) {
            return switch (String.valueOf(vrijednost)) {
                case "AKTIVAN" -> "aktivan";
                case "RAZDUZEN" -> "razdužen";
                case "BEZ_SMJESTAJA" -> "bez smještaja";
                default -> String.valueOf(vrijednost);
            };
        }
        if (tip == TipPolja.DA_NE) {
            return Boolean.TRUE.equals(vrijednost) ? "Da" : "Ne";
        }
        if (vrijednost instanceof BigDecimal b) {
            return Formatiranje.iznos(b);
        }
        if (vrijednost instanceof LocalDate d) {
            return Formatiranje.datum(d);
        }
        return String.valueOf(vrijednost);
    }

    /** Ćelija za PDF i Excel: broj i datum ostaju tipizirani, izbor i da/ne idu kao tekst. */
    public Object celija(Object vrijednost) {
        if (vrijednost == null) {
            return null;
        }
        if (tip == TipPolja.DA_NE || tip == TipPolja.IZBOR) {
            return prikaz(vrijednost);
        }
        return vrijednost;
    }

    public static List<KolonaUpita> podrazumijevane() {
        return List.of(PREZIME, IME, FAKULTET, SOBA, DUG);
    }

    private static TipKolone tipIzvjestaja(TipPolja tip) {
        return switch (tip) {
            case BROJ -> TipKolone.BROJ;
            case NOVAC -> TipKolone.IZNOS;
            case DATUM -> TipKolone.DATUM;
            default -> TipKolone.TEKST;
        };
    }

    private static String[] imena(Enum<?>[] vrijednosti) {
        return Arrays.stream(vrijednosti).map(Enum::name).toArray(String[]::new);
    }

    @Override
    public String toString() {
        return labela;
    }
}
