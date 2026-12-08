package ba.sczenica.esekretar.excel;

/** Zaglavlja i sheetovi kanonskog Excela (SRS §8.2, FR-21). Isti fajl se uvozi i izvozi. */
public final class ExcelKolone {

    public static final String SHEET_AKTIVNI = "aktivni";
    public static final String SHEET_RAZDUZENI = "razduzeni";

    public static final String IME = "Prezime (ime roditelja) ime";
    public static final String TELEFONI = "Telefoni roditelja";
    public static final String KANTON = "Kanton";
    public static final String OPCINA = "Općina";
    public static final String ADRESA = "Adresa";
    public static final String SPOL = "Spol";
    public static final String EMAIL = "E-mail";
    public static final String TELEFON = "Telefon";
    public static final String UGOVOR = "Broj ugovora";
    public static final String FAKULTET = "Fakultet";
    public static final String GODINA = "Godina studija";
    public static final String TRAJANJE = "Trajanje studija";
    public static final String UPIS = "Godina upisa";
    public static final String JMBG = "JMBG";
    public static final String LICNA = "Broj lične";
    public static final String PRIJAVA = "Datum prijave";
    public static final String SOBA = "Soba";
    public static final String ZADUZENJE = "Datum zaduženja";
    public static final String KARTICA = "Broj kartice";
    public static final String LJEKARSKO = "Ljekarsko uvjerenje";
    public static final String FAKULTETSKO = "Fakultetsko uvjerenje";

    public static final int[] MJESECI = {10, 11, 12, 1, 2, 3, 4, 5, 6, 7};

    public static final String[] ZAGLAVLJE = {
            "R.br.", IME, TELEFONI, KANTON, OPCINA, ADRESA, SPOL, EMAIL, TELEFON, UGOVOR, FAKULTET, GODINA,
            TRAJANJE, UPIS, JMBG, LICNA, PRIJAVA, SOBA, ZADUZENJE, KARTICA, LJEKARSKO, FAKULTETSKO,
            "10", "11", "12", "1", "2", "3", "4", "5", "6", "7"
    };

    private ExcelKolone() {
    }
}
