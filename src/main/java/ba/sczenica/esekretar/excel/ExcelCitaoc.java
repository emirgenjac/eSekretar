package ba.sczenica.esekretar.excel;

import ba.sczenica.esekretar.service.ValidacijaException;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Čita standardni .xlsx (kolone iz {@link ExcelKolone}, sheetovi aktivni i razduzeni)
 * i fajl sekretarice kad su kolone imenovane kraće, kao na njenom trenutnom spisku.
 */
public final class ExcelCitaoc {

    private static final Pattern IME = Pattern.compile("^(.+?)(?:\\s+\\((.+)\\))?\\s+(\\S+)$");
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("d.M.uuuu[.]");
    private static final DataFormatter TEKST = new DataFormatter(Locale.forLanguageTag("bs"));
    private static final int REDOVA_ZA_ZAGLAVLJE = 8;

    /** Standardno ime, pa nazivi kakve sekretarica već ima u fajlu. */
    private static final String[] IME_KOLONE = {
            ExcelKolone.IME, "Prezime (Ime oca) Ime", "Prezime (ime oca) ime"
    };
    private static final String[] TELEFONI_KOLONE = {ExcelKolone.TELEFONI, "Tel. roditelja", "Telefon roditelja"};
    private static final String[] KANTON_KOLONE = {ExcelKolone.KANTON};
    private static final String[] OPCINA_KOLONE = {ExcelKolone.OPCINA, "Opcina", "Opstina"};
    private static final String[] ADRESA_KOLONE = {ExcelKolone.ADRESA};
    private static final String[] SPOL_KOLONE = {ExcelKolone.SPOL};
    private static final String[] EMAIL_KOLONE = {ExcelKolone.EMAIL, "Email", "Mail"};
    private static final String[] TELEFON_KOLONE = {ExcelKolone.TELEFON, "Tel", "Mobitel"};
    private static final String[] UGOVOR_KOLONE = {ExcelKolone.UGOVOR, "Ugovor"};
    private static final String[] FAKULTET_KOLONE = {ExcelKolone.FAKULTET};
    private static final String[] GODINA_KOLONE = {ExcelKolone.GODINA, "Godina studija / ciklus", "Godina", "God."};
    private static final String[] TRAJANJE_KOLONE = {ExcelKolone.TRAJANJE, "Trajanje", "Traj."};
    private static final String[] UPIS_KOLONE = {ExcelKolone.UPIS, "Upis"};
    private static final String[] JMBG_KOLONE = {ExcelKolone.JMBG, "JMBG / pasoš", "JMBG / pasos"};
    private static final String[] LICNA_KOLONE = {ExcelKolone.LICNA, "Lična", "Licna", "Lična karta"};
    private static final String[] PRIJAVA_KOLONE = {ExcelKolone.PRIJAVA};
    private static final String[] SOBA_KOLONE = {ExcelKolone.SOBA, "Broj sobe"};
    private static final String[] ZADUZENJE_KOLONE = {ExcelKolone.ZADUZENJE, "Zaduženje", "Zaduzenje"};
    private static final String[] KARTICA_KOLONE = {ExcelKolone.KARTICA, "Kartica"};
    private static final String[] LJEKARSKO_KOLONE = {ExcelKolone.LJEKARSKO, "Ljekarsko", "Ljek."};
    private static final String[] FAKULTETSKO_KOLONE = {ExcelKolone.FAKULTETSKO, "Fakultetsko", "Fak."};
    private static final String[] UVJERENJA_KOLONE = {"Uvjerenja", "Uvjerenje"};
    private static final String[][] MJESEC_KOLONE = {
            {"10", "Oktobar"},
            {"11", "Novembar"},
            {"12", "Decembar"},
            {"1", "Januar"},
            {"2", "Februar"},
            {"3", "Mart"},
            {"4", "April"},
            {"5", "Maj"},
            {"6", "Juni", "Jun"},
            {"7", "Juli", "Jul"}
    };

    private ExcelCitaoc() {
    }

    public static List<ExcelRed> procitaj(Path fajl) {
        try (InputStream in = Files.newInputStream(fajl); Workbook wb = new XSSFWorkbook(in)) {
            List<ExcelRed> aktivni = new ArrayList<>();
            List<ExcelRed> razduzeni = new ArrayList<>();
            List<Sheet> nepoznati = new ArrayList<>();
            for (int i = 0; i < wb.getNumberOfSheets(); i++) {
                Sheet sheet = wb.getSheetAt(i);
                Boolean jeRazduzeni = razduzeniSheet(sheet.getSheetName());
                if (jeRazduzeni == null) {
                    nepoznati.add(sheet);
                } else if (jeRazduzeni) {
                    razduzeni.addAll(sheet(sheet, true));
                } else {
                    aktivni.addAll(sheet(sheet, false));
                }
            }
            if (aktivni.isEmpty()) {
                for (Sheet sheet : nepoznati) {
                    if (nadjiZaglavlje(sheet) >= 0) {
                        aktivni.addAll(sheet(sheet, false));
                        break;
                    }
                }
            }
            if (aktivni.isEmpty() && razduzeni.isEmpty()) {
                throw new ValidacijaException(
                        "Fajl nema sheet „aktivni“ ni „razduzeni“, niti tabelu sa kolonom imena studenta.");
            }
            aktivni.addAll(razduzeni);
            return aktivni;
        } catch (IOException e) {
            throw new ValidacijaException("Excel se ne može pročitati: " + e.getMessage());
        }
    }

    /** {@code true} razduženi, {@code false} aktivni, {@code null} nije poznat sheet. */
    private static Boolean razduzeniSheet(String ime) {
        String kljuc = kljuc(ime);
        if (kljuc.equals(ExcelKolone.SHEET_AKTIVNI) || kljuc.startsWith(ExcelKolone.SHEET_AKTIVNI + " ")) {
            return false;
        }
        if (kljuc.contains("razdu")) {
            return true;
        }
        return null;
    }

    private static List<ExcelRed> sheet(Sheet sheet, boolean razduzeni) {
        int redZaglavlja = nadjiZaglavlje(sheet);
        if (redZaglavlja < 0) {
            throw new ValidacijaException("Sheet „" + sheet.getSheetName() + "“ nema kolonu imena. Očekivano je „"
                    + ExcelKolone.IME + "“ ili naziv iz postojećeg fajla, npr. „Prezime (Ime oca) Ime“.");
        }
        Map<String, Integer> kolone = zaglavlje(sheet.getRow(redZaglavlja));
        List<ExcelRed> redovi = new ArrayList<>();
        for (int r = redZaglavlja + 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null || prazan(row, kolone)) {
                continue;
            }
            redovi.add(red(row, kolone, razduzeni));
        }
        return redovi;
    }

    private static int nadjiZaglavlje(Sheet sheet) {
        int zadnji = Math.min(REDOVA_ZA_ZAGLAVLJE - 1, sheet.getLastRowNum());
        for (int r = 0; r <= zadnji; r++) {
            Row row = sheet.getRow(r);
            if (row != null && indeks(zaglavlje(row), IME_KOLONE) != null) {
                return r;
            }
        }
        return -1;
    }

    private static Map<String, Integer> zaglavlje(Row zaglavlje) {
        Map<String, Integer> kolone = new HashMap<>();
        for (Cell celija : zaglavlje) {
            String naziv = kljuc(TEKST.formatCellValue(celija));
            if (!naziv.isEmpty()) {
                kolone.put(naziv, celija.getColumnIndex());
            }
        }
        return kolone;
    }

    /** Usporedba bez velikih slova, kvačica i tačke na kraju, da „Općina“ i „God.“ prođu. */
    static String kljuc(String naziv) {
        String s = Normalizer.normalize(naziv, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        s = s.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
        while (s.endsWith(".")) {
            s = s.substring(0, s.length() - 1).strip();
        }
        return s;
    }

    private static Integer indeks(Map<String, Integer> kolone, String... nazivi) {
        for (String naziv : nazivi) {
            Integer indeks = kolone.get(kljuc(naziv));
            if (indeks != null) {
                return indeks;
            }
        }
        return null;
    }

    private static boolean prazan(Row row, Map<String, Integer> kolone) {
        return tekst(row, indeks(kolone, IME_KOLONE)).isBlank()
                && tekst(row, indeks(kolone, JMBG_KOLONE)).isBlank();
    }

    private static ExcelRed red(Row row, Map<String, Integer> kolone, boolean razduzeni) {
        ExcelRed red = new ExcelRed(row.getRowNum() + 1, razduzeni);
        ime(red, tekst(row, indeks(kolone, IME_KOLONE)));
        red.telefoniRoditelja(telefoni(tekst(row, indeks(kolone, TELEFONI_KOLONE))));
        red.kanton(prazno(tekst(row, indeks(kolone, KANTON_KOLONE))));
        red.opcina(prazno(tekst(row, indeks(kolone, OPCINA_KOLONE))));
        red.adresa(prazno(tekst(row, indeks(kolone, ADRESA_KOLONE))));
        red.spol(prazno(tekst(row, indeks(kolone, SPOL_KOLONE))));
        red.email(prazno(tekst(row, indeks(kolone, EMAIL_KOLONE))));
        red.telefon(prazno(tekst(row, indeks(kolone, TELEFON_KOLONE))));
        red.brojUgovora(prazno(tekst(row, indeks(kolone, UGOVOR_KOLONE))));
        red.fakultet(prazno(tekst(row, indeks(kolone, FAKULTET_KOLONE))));
        red.godinaStudija(prazno(tekst(row, indeks(kolone, GODINA_KOLONE))));
        red.trajanjeStudija(broj(red, tekst(row, indeks(kolone, TRAJANJE_KOLONE)), ExcelKolone.TRAJANJE));
        red.godinaUpisa(broj(red, tekst(row, indeks(kolone, UPIS_KOLONE)), ExcelKolone.UPIS));
        red.jmbg(prazno(tekst(row, indeks(kolone, JMBG_KOLONE))));
        red.brojLicne(prazno(tekst(row, indeks(kolone, LICNA_KOLONE))));
        red.datumPrijave(datum(red, row, indeks(kolone, PRIJAVA_KOLONE), ExcelKolone.PRIJAVA));
        red.soba(brojSobe(tekst(row, indeks(kolone, SOBA_KOLONE))));
        red.datumZaduzenja(datum(red, row, indeks(kolone, ZADUZENJE_KOLONE), ExcelKolone.ZADUZENJE));
        red.brojKartice(prazno(tekst(row, indeks(kolone, KARTICA_KOLONE))));
        uvjerenja(red, row, kolone);
        for (int i = 0; i < ExcelKolone.MJESECI.length; i++) {
            int mjesec = ExcelKolone.MJESECI[i];
            BigDecimal iznos = iznos(red, tekst(row, indeks(kolone, MJESEC_KOLONE[i])), mjesec);
            if (iznos != null) {
                red.uplate().put(mjesec, iznos);
            }
        }
        return red;
    }

    /** Dva stupca, ili jedan „Uvjerenja“ u obliku DA/DA. */
    private static void uvjerenja(ExcelRed red, Row row, Map<String, Integer> kolone) {
        Integer ljekarsko = indeks(kolone, LJEKARSKO_KOLONE);
        Integer fakultetsko = indeks(kolone, FAKULTETSKO_KOLONE);
        if (ljekarsko != null || fakultetsko != null) {
            red.ljekarsko(da(tekst(row, ljekarsko)));
            red.fakultetsko(da(tekst(row, fakultetsko)));
            return;
        }
        String spojeno = tekst(row, indeks(kolone, UVJERENJA_KOLONE));
        if (spojeno.isBlank()) {
            return;
        }
        String[] dijelovi = spojeno.split("[/|,]");
        red.ljekarsko(da(dijelovi[0]));
        red.fakultetsko(dijelovi.length > 1 ? da(dijelovi[1]) : da(dijelovi[0]));
    }

    public static void ime(ExcelRed red, String puno) {
        if (puno == null || puno.isBlank()) {
            red.greska("nema ime i prezime");
            return;
        }
        Matcher m = IME.matcher(puno.strip());
        if (!m.matches()) {
            red.greska("ime nije u obliku „Prezime (ime roditelja) Ime“");
            return;
        }
        red.prezime(m.group(1).strip());
        red.imeRoditelja(m.group(2) == null ? null : m.group(2).strip());
        red.ime(m.group(3).strip());
    }

    private static List<String> telefoni(String tekst) {
        if (tekst.isBlank()) {
            return List.of();
        }
        List<String> brojevi = new ArrayList<>();
        for (String dio : tekst.split("[,;\\r\\n]+")) {
            if (!dio.isBlank()) {
                brojevi.add(dio.strip());
            }
        }
        return brojevi;
    }

    private static Integer broj(ExcelRed red, String tekst, String kolona) {
        if (tekst.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(tekst.replace(".", "").strip());
        } catch (NumberFormatException e) {
            red.greska(kolona + " nije broj");
            return null;
        }
    }

    private static LocalDate datum(ExcelRed red, Row row, Integer indeks, String naziv) {
        if (indeks == null) {
            return null;
        }
        Cell celija = row.getCell(indeks);
        if (celija == null) {
            return null;
        }
        if (celija.getCellType() == org.apache.poi.ss.usermodel.CellType.NUMERIC && DateUtil.isCellDateFormatted(celija)) {
            return celija.getLocalDateTimeCellValue().toLocalDate();
        }
        String tekst = TEKST.formatCellValue(celija).strip();
        if (tekst.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(tekst, DATUM);
        } catch (DateTimeParseException e) {
            red.greska(naziv + " nije datum");
            return null;
        }
    }

    private static BigDecimal iznos(ExcelRed red, String tekst, int mjesec) {
        if (tekst.isBlank()) {
            return null;
        }
        String cisto = tekst.toLowerCase(Locale.ROOT).replace("km", "").replace(" ", "").strip();
        if (cisto.contains(",")) {
            cisto = cisto.replace(".", "").replace(',', '.');
        }
        if (cisto.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(cisto);
        } catch (NumberFormatException e) {
            red.greska("uplata za mjesec " + mjesec + " nije iznos");
            return null;
        }
    }

    private static boolean da(String tekst) {
        String s = tekst.strip().toLowerCase(Locale.ROOT);
        return s.equals("da") || s.equals("true") || s.equals("1");
    }

    private static String tekst(Row row, Integer indeks) {
        if (indeks == null) {
            return "";
        }
        Cell celija = row.getCell(indeks);
        return celija == null ? "" : TEKST.formatCellValue(celija).strip();
    }

    private static String prazno(String tekst) {
        return tekst.isBlank() ? null : tekst;
    }

    /** Broj sobe iz teksta ili iz numeričke ćelije („9“ i „9.0“ su ista soba). Prazno nije greška. */
    private static String brojSobe(String tekst) {
        if (tekst.isBlank()) {
            return null;
        }
        String s = tekst.strip();
        if (s.matches("\\d+[.,]0+")) {
            s = s.substring(0, s.indexOf(s.contains(",") ? ',' : '.'));
        }
        return s;
    }
}
